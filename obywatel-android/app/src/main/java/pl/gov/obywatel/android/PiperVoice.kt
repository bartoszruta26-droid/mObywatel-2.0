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

    init {
        val config = JSONObject(File(dir, "voice.onnx.json").readText())
        require(config.getString("phoneme_type") == "text" && config.getInt("num_speakers") == 1 &&
            config.getString("reader_quality") == quality.name &&
            config.getJSONObject("audio").getInt("sample_rate") == quality.hz) {
            "Oczekiwano polskiego modelu tekstowego z trenera Lektora"
        }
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
        val ids = piperIds(text, alphabet)
        val n = ids.size.toLong()
        return OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1,n)).use { input ->
            OnnxTensor.createTensor(env, LongBuffer.wrap(longArrayOf(n)), longArrayOf(1)).use { length ->
                OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(.667f,1f,.8f)), longArrayOf(3)).use { scales ->
                    model.run(mapOf("input" to input, "input_lengths" to length, "scales" to scales)).use {
                        val buffer = (it[0] as OnnxTensor).floatBuffer
                        require(buffer.remaining() in 2..quality.hz * 90)
                        val wave = FloatArray(buffer.remaining())
                        buffer.get(wave)
                        piperResample(wave, quality.hz).also { pcm ->
                            check(pcm.hasReaderSignal()) { "Piper zwrócił ciszę" }
                        }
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

    suspend fun install(c: Context, slot: Int, uri: Uri): PiperQuality = withContext(Dispatchers.IO) {
        val tmp = File(c.noBackupFilesDir, "piper-new-" + UUID.randomUUID())
        check(tmp.mkdir())
        try {
            val limits = mapOf("voice.onnx" to 320_000_000L, "voice.onnx.json" to 1_000_000L)
            ZipInputStream(checkNotNull(c.contentResolver.openInputStream(uri)).buffered()).use { zip ->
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
            val hash = config.getString("reader_source")
            PiperVoice(tmp, q).use { it.speak("Dzień dobry.") }
            LocalPolishVoice.withSource(c, slot) { bytes ->
                check(hash == sourceHash(bytes)) { "Pakiet pochodzi z innego profilu głosu" }
                gate.withLock {
                    check(!SystemReader.enabled(c))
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

    fun sourceHash(bytes: ByteArray) = java.security.MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }
}
