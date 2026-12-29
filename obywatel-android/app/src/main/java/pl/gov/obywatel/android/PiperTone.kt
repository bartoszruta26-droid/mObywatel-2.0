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

    suspend fun reference(c: Context, key: String, slot: Int): Pair<DoubleArray,Int>? = withContext(Dispatchers.Default) {
        val prefs = c.getSharedPreferences("reader_voice",0)
        val amount = prefs.getInt(key,0)
        if (amount <= 0 || !LocalPolishVoice.hasVoice(c,slot)) return@withContext null
        val bytes = LocalPolishVoice.withSource(c,slot) { it }
        if (prefs.getString("$key:source",null) != PiperLibrary.sourceHash(bytes)) return@withContext null
        val rows = VoiceTakes.unpack(bytes).map {
            ensureActive()
            bands(it,24000)
        }
        DoubleArray(hz.size) { k -> rows.map { it[k] }.average() } to amount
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
