// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.*
import kotlinx.coroutines.*

internal object PiperTone {
    private val hz = intArrayOf(160,320,640,1280,2560,5120)
    fun key(engine: String, voice: String, slot: Int) = "tone:$slot:${engine.length}:$engine:$voice"

    // Constant-Q bandpass energies, independent of recording level.
    fun bands(x: FloatArray, rate: Int): DoubleArray {
        require(rate in 16000..192000 && x.isNotEmpty())
        val db = DoubleArray(hz.size) { k ->
            val w = 2*PI*hz[k]/rate
            val alpha = sin(w)/2.8
            val b = alpha/(1+alpha)
            val a1 = 2*cos(w)/(1+alpha)
            val a2 = (1-alpha)/(1+alpha)
            var last = 0.0
            var older = 0.0
            var sum = 0.0
            for (i in 2 until x.size) {
                val y = b*(x[i]-x[i-2])+a1*last-a2*older
                older = last
                last = y
                sum += y*y
            }
            10*log10(sum/x.size+1e-12)
        }
        require(db.all { it.isFinite() } && db.max() > -75) { "Za słaby sygnał do dopasowania barwy" }
        val mean = db.average()
        return DoubleArray(db.size) { db[it]-mean }
    }

    fun gains(ref: DoubleArray, src: DoubleArray, percent: Int) =
        DoubleArray(hz.size) { (ref[it]-src[it]).coerceIn(-6.0,6.0)*percent.coerceIn(0,100)/100 }

    fun weighted(rows: List<DoubleArray>, scores: DoubleArray): DoubleArray {
        require(rows.isNotEmpty() && rows.size == scores.size && scores.all { it in -1.0..1.0 })
        val weights = scores.map { exp(5.0*it) }
        return DoubleArray(rows.first().size) { k ->
            rows.indices.sumOf { rows[it][k]*weights[it] } / weights.sum()
        }
    }

    fun clips(bytes: ByteArray) = VoiceTakes.unpack(bytes).flatMap { VoiceTakes.windows(it) }
        .filter { it.hasReaderSignal() }.also { require(it.isNotEmpty()) }

    data class Match(val hash: String, val scores: String, val level: Int)

    fun bestLevel(levels: List<Int>, similarities: DoubleArray): Int {
        require(levels.first()==0 && levels.size==similarities.size && similarities.all { it.isFinite() })
        return levels[similarities.indices.maxBy { similarities[it] }]
    }

    suspend fun calibrate(c: Context, slot: Int, engine: String, voice: String, maximum: Int): Match =
        withContext(Dispatchers.IO) {
            require(maximum in 1..100 && engine.isNotBlank() && engine != c.packageName)
            val bytes = LocalPolishVoice.withSource(c,slot) { it }
            val target = LocalPolishVoice.speakerTarget(c,slot,bytes)
            val real = clips(bytes)
            val scores = LocalPolishVoice.scoreClips(c,target,real)
            val reference = weighted(real.map { bands(it,24000) },scores)
            val dir = File(c.cacheDir,"tone-"+java.util.UUID.randomUUID())
            check(dir.mkdir())
            try {
                // Only this fixed probe is sent to the offline voice engine.
                val phrase = "W pogodny dzień wybraliśmy się na spacer po lesie."
                val job = ReadingJob(phrase,engine,voice,"pl","",1f,false,calibration=true)
                c.renderSpeech(job,dir,"pl" to listOf(phrase)) { _,_,_ -> }
                val levels = listOf(0,maximum/3,maximum*2/3,maximum).distinct()
                val tests = levels.map { level ->
                    ensureActive()
                    val file = File(dir,"0.wav").copyTo(File(dir,"test-$level.wav"))
                    // Same format conversion and zero gain for the control and all variants.
                    val eq = if (level==0) emptyList() else filters(file,reference to level)
                    val out = File(dir,"out-$level.wav")
                    val result = com.arthenica.ffmpegkit.FFmpegKit.executeWithArguments(arrayOf(
                        "-nostdin","-y","-i",file.path,"-af",
                        (eq+"aresample=24000:resampler=soxr:precision=28").joinToString(","),
                        "-ac","1","-c:a","pcm_s16le",out.path))
                    check(com.arthenica.ffmpegkit.ReturnCode.isSuccess(result.returnCode)) { "Błąd próby barwy" }
                    val pcm = ReaderWave.piperSamples(out)
                    pcm.copyOf(min(pcm.size,240000))
                }
                val best = bestLevel(levels,LocalPolishVoice.scoreClips(c,target,tests))
                check(best>0) { "Brak poprawy na frazie kontrolnej. Zachowano wcześniejsze ustawienia." }
                val hash = PiperLibrary.sourceHash(bytes)
                check(LocalPolishVoice.withSource(c,slot) { PiperLibrary.sourceHash(it) }==hash) { "Profil zmieniony" }
                Match(hash,scores.joinToString(","),best)
            } finally { dir.deleteRecursively() }
        }

    suspend fun reference(c: Context, key: String, slot: Int): Pair<DoubleArray,Int>? = withContext(Dispatchers.Default) {
        val prefs = c.getSharedPreferences("reader_voice",0)
        val amount = prefs.getInt(key,0)
        if (amount <= 0 || !LocalPolishVoice.hasVoice(c,slot)) return@withContext null
        val bytes = LocalPolishVoice.withSource(c,slot) { it }
        if (prefs.getString("$key:source",null) != PiperLibrary.sourceHash(bytes)) return@withContext null
        val scores = prefs.getString("$key:scores",null)?.split(",")?.map { it.toDouble() }
            ?.toDoubleArray() ?: return@withContext null
        val rows = clips(bytes).map {
            ensureActive()
            bands(it,24000)
        }
        weighted(rows,scores) to amount
    }

    fun filters(file: File, tone: Pair<DoubleArray,Int>): List<String> {
        val (info, offset) = ReaderWave.header(file)
        require(info.bits == 16 && info.channels in 1..2 && info.rate in 16000..192000) {
            "Dopasowanie barwy wymaga WAV PCM16 od 16 kHz. Wyłącz dopasowanie dla tego silnika."
        }
        val n = min(info.frames,info.rate*8L).toInt()
        if (n < info.rate/4) return emptyList()
        val data = ByteArray(n*info.channels*2)
        RandomAccessFile(file,"r").use { it.seek(offset.toLong()); it.readFully(data) }
        val buffer = java.nio.ByteBuffer.wrap(data).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val x = FloatArray(n) {
            var sum = 0
            repeat(info.channels) { sum += buffer.short.toInt() }
            sum/(32768f*info.channels)
        }
        val src = try { bands(x,info.rate) } catch (_: IllegalArgumentException) { return emptyList() }
        val levels = gains(tone.first,src,tone.second)
        return hz.indices.map { "equalizer=f=${hz[it]}:t=q:w=1.4:g=${levels[it]}" } +
            "alimiter=limit=0.96:level=false"
    }
}
