// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import ai.onnxruntime.*
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.text.Normalizer
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.*

internal enum class PiperQuality(val hz: Int) { LOW(16000), MEDIUM(22050), HIGH(22050) }

internal fun piperIds(text: String, alphabet: Map<String, Long>): LongArray {
    val normalized = Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD)
    val ids = mutableListOf(alphabet.getValue("^"), alphabet.getValue("_"))
    for (ch in normalized) {
        if (ch in "^_$") continue
        val code = alphabet[ch.toString()] ?: alphabet.getValue(" ")
        ids.add(code)
        ids.add(alphabet.getValue("_"))
    }
    require(ids.size in 3..2048) { "Pusty lub zbyt długi fragment Pipera" }
    ids.add(alphabet.getValue("$"))
    return ids.toLongArray()
}

internal fun piperResample(input: FloatArray, rate: Int): FloatArray {
    require(input.size in 2..rate * 90 && input.all { it.isFinite() })
    return FloatArray((input.size * 24000L / rate).toInt()) { i ->
        val position = i.toDouble() * rate / 24000
        val left = position.toInt()
        input[left] + (input[min(left+1, input.lastIndex)] - input[left]) * (position-left).toFloat()
    }
}

internal fun voiceCosine(a: FloatArray, b: FloatArray): Double {
    require(a.isNotEmpty() && a.size == b.size)
    val norm = sqrt(a.sumOf { it.toDouble()*it } * b.sumOf { it.toDouble()*it })
    require(norm.isFinite() && norm > 0)
    return (a.indices.sumOf { a[it].toDouble()*b[it] } / norm).coerceIn(-1.0, 1.0)
}

internal class PiperVoice(dir: File, val quality: PiperQuality) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val alphabet: Map<String, Long>
    private val model: OrtSession
    val decoder: MobileDecoder?

    init {
        val config = JSONObject(File(dir, "voice.onnx.json").readText())
        require(config.getString("phoneme_type") == "text" && config.getInt("num_speakers") == 1 &&
            config.getString("reader_quality") == quality.name &&
            config.getJSONObject("audio").getInt("sample_rate") == quality.hz) {
            "Oczekiwano polskiego modelu tekstowego z trenera Lektora"
        }
        decoder = if (config.has("mobile_channels")) {
            val channels = config.getInt("mobile_channels")
            require(quality == PiperQuality.MEDIUM && channels in 2..64)
            val weights = config.optJSONArray("mobile_gains")
            MobileDecoder(FloatArray(channels) { weights?.getDouble(it)?.toFloat() ?: 1f })
        } else null
        val map = config.getJSONObject("phoneme_id_map")
        val count = config.getInt("num_symbols")
        require(count in 4..4096 && map.length() <= count)
        alphabet = map.keys().asSequence().associateWith {
            val row = map.getJSONArray(it)
            require(row.length() == 1)
            row.getLong(0).also { value -> require(value in 0L until count.toLong()) }
        }
        require(listOf("^", "_", "$", " ", "ł", "a", "g").all { it in alphabet })
        model = OrtSession.SessionOptions().use {
            it.setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 7))
            it.setMemoryPatternOptimization(false)
            env.createSession(File(dir, "voice.onnx").path, it)
        }
    }

    fun speak(text: String): FloatArray {
        val x = raw(text)
        return piperResample(decoder?.render(x) ?: x, quality.hz).also {
            check(it.hasReaderSignal()) { "Piper zwrócił ciszę" }
        }
    }

    fun raw(text: String): FloatArray {
        val ids = piperIds(text, alphabet)
        val n = ids.size.toLong()
        return OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1,n)).use { input ->
            OnnxTensor.createTensor(env, LongBuffer.wrap(longArrayOf(n)), longArrayOf(1)).use { length ->
                OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(.667f,1f,.8f)), longArrayOf(3)).use { scales ->
                    model.run(mapOf("input" to input, "input_lengths" to length, "scales" to scales)).use {
                        val buffer = (it[0] as OnnxTensor).floatBuffer
                        val channels = decoder?.gains?.size ?: 1
                        if (decoder != null) {
                            val shape = (it[0] as OnnxTensor).info.shape
                            require(shape.size == 3 && shape[0] == 1L && shape[1] == channels.toLong())
                        }
                        require(buffer.remaining() in 2..min(quality.hz * 90 * channels, 24000000))
                        FloatArray(buffer.remaining()).also { data -> buffer.get(data) }
                    }
                }
            }
        }
    }
    override fun close() = model.close()
}

internal object PiperLibrary {
    private val gate = Mutex()
    private fun prefs(c: Context) = c.getSharedPreferences("reader_voice", 0)
    private fun root(c: Context, slot: Int) = File(c.noBackupFilesDir, "piper-$slot")
    fun selected(c: Context, slot: Int) = PiperQuality.entries.firstOrNull {
        it.name == prefs(c).getString("piper-$slot", null) && installed(c, slot, it)
    }
    fun installed(c: Context, slot: Int, q: PiperQuality) =
        File(root(c, slot), q.name + "/voice.onnx").isFile

    fun select(c: Context, slot: Int, q: PiperQuality?) {
        check(!SystemReader.enabled(c)) { "Najpierw wyłącz głos systemowy" }
        require(q == null || installed(c, slot, q))
        PiperSource.save(c, slot, null)
        prefs(c).edit().putString("piper-$slot", q?.name).apply()
    }

    suspend fun erase(c: Context, slot: Int) = gate.withLock {
        select(c, slot, null)
        check(root(c, slot).deleteRecursively()) { "Nie udało się usunąć modeli Piper" }
    }

    suspend fun open(c: Context, slot: Int, q: PiperQuality) = gate.withLock {
        PiperVoice(File(root(c, slot), q.name), q)
    }

    suspend fun install(c: Context, slot: Int, uri: Uri?, base: Pair<String,String>? = null): PiperQuality = withContext(Dispatchers.IO) {
        val tmp = File(c.noBackupFilesDir, "piper-new-" + UUID.randomUUID())
        check(tmp.mkdir())
        try {
            val limits = mapOf("voice.onnx" to 320_000_000L, "voice.onnx.json" to 1_000_000L)
            val source = if (base == null) checkNotNull(c.contentResolver.openInputStream(requireNotNull(uri)))
                else downloadBase(tmp, base.first, base.second).inputStream()
            ZipInputStream(source.buffered()).use { zip ->
                while (true) {
                    ensureActive()
                    val entry = zip.nextEntry ?: break
                    val limit = requireNotNull(limits[entry.name]) { "Wybierz gotowy pakiet głosu, nie zbiór treningowy" }
                    val out = File(tmp, entry.name)
                    require(!out.exists())
                    out.outputStream().buffered().use { dest ->
                        var total = 0L
                        val buf = ByteArray(65536)
                        while (true) {
                            ensureActive()
                            val n = zip.read(buf)
                            if (n < 0) break
                            total += n
                            require(total <= limit)
                            dest.write(buf,0,n)
                        }
                    }
                }
            }
            val config = JSONObject(File(tmp,"voice.onnx.json").readText())
            val q = PiperQuality.valueOf(config.getString("reader_quality"))
            if (base != null) {
                check(File(tmp,"base.zip").delete())
                require(q == PiperQuality.MEDIUM && config.has("mobile_channels") && !config.has("mobile_gains"))
                val bytes = LocalPolishVoice.withSource(c,slot) { it }
                val speaker = LocalPolishVoice.speakerTarget(c,slot,bytes)
                val clips = PiperTone.clips(bytes)
                val scores = LocalPolishVoice.scoreClips(c,speaker,clips)
                val candidates = mutableListOf<FloatArray>()
                val outputs = mutableListOf<FloatArray>()
                PiperVoice(tmp,q).use { voice ->
                    val decoder = requireNotNull(voice.decoder)
                    val refs = clips.map { clip ->
                        val ref = FloatArray(clip.size * 22050 / 24000) { i ->
                            val pos = i * 24000.0 / 22050
                            val a = pos.toInt()
                            clip[a]+(clip[min(a+1,clip.lastIndex)]-clip[a])*(pos-a).toFloat()
                        }
                        decoder.features(ref)
                    }
                    val target = PiperTone.weighted(refs,scores)
                    for (phrase in listOf("Pójdziemy dziś na spacer.", "Ciepły wiatr porusza liśćmi.", "Jutro rano zaczynamy.")) {
                        ensureActive()
                        val x = voice.raw(phrase)
                        repeat(12) {
                            ensureActive()
                            decoder.step(x,target)
                        }
                    }
                    // Same held-out latent signal for all candidates. Never added to training data.
                    val probe = voice.raw("Wczoraj po południu spotkaliśmy się w parku.")
                    for (scale in listOf(0f,.5f,1f)) {
                        val gains = FloatArray(decoder.gains.size) { 1f+scale*(decoder.gains[it]-1f) }
                        candidates.add(gains)
                        outputs.add(piperResample(MobileDecoder(gains).render(probe),q.hz).let { it.copyOf(min(it.size,240000)) })
                    }
                }
                val similarity = LocalPolishVoice.scoreClips(c,speaker,outputs)
                val best = similarity.indices.maxBy { similarity[it] }
                check(best != 0 && similarity[best] > similarity[0]) {
                    "Dostrojenie nie poprawiło podobieństwa na frazie kontrolnej. Nie zapisano modelu."
                }
                config.put("mobile_gains",org.json.JSONArray(candidates[best].map { it.toDouble() }))
                config.put("reader_source",sourceHash(bytes))
                File(tmp,"voice.onnx.json").writeText(config.toString())
            }
            ensureActive()
            val hash = config.getString("reader_source")
            PiperVoice(tmp, q).use { it.speak("Dzień dobry.") }
            LocalPolishVoice.withSource(c, slot) { bytes ->
                check(hash == sourceHash(bytes)) { "Pakiet pochodzi z innego profilu głosu" }
                gate.withLock {
                    check(!SystemReader.enabled(c))
                    ensureActive()
                    if (base != null) check(!installed(c,slot,q)) { "Wybierz profil bez modelu Medium" }
                    val root = root(c,slot).apply { mkdirs() }
                    val target = File(root,q.name)
                    val backup = File(root,q.name + ".old")
                    if (backup.exists() && !target.exists()) check(backup.renameTo(target))
                    check(backup.deleteRecursively())
                    if (target.exists()) check(target.renameTo(backup))
                    if (!tmp.renameTo(target)) {
                        backup.renameTo(target)
                        error("Błąd instalacji głosu")
                    }
                    backup.deleteRecursively()
                    select(c, slot, q)
                }
            }
            q
        } finally { tmp.deleteRecursively() }
    }

    private suspend fun downloadBase(tmp: File, url: String, checksum: String): File {
        require(checksum.matches(Regex("[a-fA-F0-9]{64}"))) { "Podaj SHA-256 bazy" }
        val link = java.net.URL(url)
        require(link.protocol == "https" && link.userInfo == null)
        val conn = link.openConnection() as javax.net.ssl.HttpsURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        val archive = File(tmp,"base.zip")
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        try {
            check(conn.responseCode == 200) { "Podaj bezpośredni adres HTTPS bazy" }
            conn.inputStream.use { input ->
                archive.outputStream().use { out ->
                    val buf = ByteArray(65536)
                    var size = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        size += n
                        require(size <= 325000000L)
                        digest.update(buf,0,n)
                        out.write(buf,0,n)
                    }
                }
            }
        } finally { conn.disconnect() }
        check(digest.digest().joinToString("") { "%02x".format(it) }.equals(checksum,true)) { "Błędna suma bazy" }
        return archive
    }

    fun sourceHash(bytes: ByteArray) = java.security.MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }
}
