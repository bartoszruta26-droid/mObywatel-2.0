// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import ai.onnxruntime.*
import android.content.Context
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.URL
import java.nio.*

// NNAPI and QNN are only registered on the audio graphs in open().
internal fun readerGenerationBackend(requested: String, coolingDown: Boolean, hasXnnpack: Boolean): String =
    if (!coolingDown && hasXnnpack && requested in listOf("AUTO", "XNNPACK")) "XNNPACK" else "CPU"

internal fun readerPrecision(manual: String?, q4: Boolean, fp32: Boolean, fp16: Boolean = false, q4f16: Boolean = false): String = when {
    manual != null && manual in setOf("language_model", "language_model_q4", "language_model_fp16", "language_model_q4f16") -> manual
    q4 -> "language_model_q4"
    q4f16 -> "language_model_q4f16"
    fp16 -> "language_model_fp16"
    fp32 -> "language_model"
    else -> "language_model_q4"
}

internal object LocalPolishVoice {
    private val lock = Mutex()
    internal var probeSettings: android.os.Bundle? = null
    suspend fun exclusiveProbe(work: suspend () -> Unit) = lock.withLock { work() }
    private val revisions = LongArray(8)
    class Session(val allowBenchmark: Boolean = true) : AutoCloseable {
        val speakers = SpeakerCache<EncodedVoice>()
        val piper = WarmGraph<PiperVoice>()
        val multi8 = WarmGraph<Multi8>()
        val bindings = java.util.concurrent.ConcurrentHashMap<Int,PiperSource>()
        val embeddings = WarmGraph<OrtSession>()
        val generator = WarmGraph<OrtSession>()
        fun cool() {
            try { generator.close() } finally { embeddings.close() }
        }
        var tokenizer: JSONObject? = null
        override fun close() {
            tokenizer = null
            try { cool() } finally { try { multi8.close() } finally { try { piper.close() } finally { speakers.close() } } }
        }
    }
    val diagnostic = kotlinx.coroutines.flow.MutableStateFlow("")
    val models = mapOf("language_model_q4" to "Q4 • 1,55 GB",
        "language_model_q4f16" to "Q4F16 • 1,50 GB", "language_model_fp16" to "FP16 • 2,24 GB",
        "language_model" to "FP32 • 3,28 GB")
    private val sizes = mapOf("tokenizer.json" to 71798L,
        "language_model_fp16.onnx" to 172657L,
        "language_model_fp16.onnx_data" to 1040316416L,
        "language_model_q4f16.onnx" to 229388L,
        "language_model_q4f16.onnx_data" to 304737408L,
        "language_model.onnx" to 171387L, "language_model.onnx_data" to 2080632832L,
        "language_model_q4.onnx" to 227911L, "language_model_q4.onnx_data" to 353621248L,
        "embed_tokens.onnx" to 13286L, "embed_tokens.onnx_data" to 68390912L,
        "conditional_decoder.onnx" to 6350448L, "conditional_decoder.onnx_data" to 533970816L,
        "speech_encoder.onnx" to 1184608L, "speech_encoder.onnx_data" to 591274880L)
    fun automatic(c: Context) = c.getSharedPreferences("reader_voice", 0).getString("graph", null).orEmpty() !in models.keys
    fun active(c: Context): String {
        val manual = c.getSharedPreferences("reader_voice", 0).getString("graph", null)
        if (manual != null && manual in models) return manual
        return readerPrecision(null, installed(c, "language_model_q4"), installed(c, "language_model"),
            installed(c, "language_model_fp16"), installed(c, "language_model_q4f16"))
    }
    fun useAutomatic(c: Context) {
        c.getSharedPreferences("reader_voice", 0).edit().remove("graph").apply()
    }
    fun activate(c: Context, graph: String) {
        check(installed(c, graph)) { "Najpierw pobierz komplet plików" }
        c.getSharedPreferences("reader_voice", 0).edit().putString("graph", graph).apply()
    }
    private fun root(c: Context) = File(c.noBackupFilesDir, "chatter-pl").apply { mkdirs() }
    private fun profile(c: Context, slot: Int) = File(root(c), "speaker-$slot.bin")
    private fun sample(c: Context, slot: Int = c.readerStyle().slot) =
        File(root(c), if (slot == 0) "reference.f32" else "voice-$slot.f32")
    fun durationMs(c: Context, slot: Int) = sample(c, slot).length() / 96L
    fun hasVoice(c: Context, slot: Int) = sample(c, slot).isFile
    private fun assets(graph: String) = listOf("tokenizer.json") +
        listOf("speech_encoder", "embed_tokens", graph, "conditional_decoder").flatMap { listOf("onnx/$it.onnx", "onnx/$it.onnx_data") }
    private fun asset(c: Context, path: String) = File(root(c), path.substringAfterLast('/'))

    fun installed(c: Context, graph: String) = graph in models && assets(graph).all {
        val file = asset(c, it)
        file.length() == sizes.getValue(file.name)
    }
    fun ready(c: Context) = sample(c).isFile && installed(c, active(c))

    suspend fun copyModels(c: Context, tree: Uri, restore: Boolean, progress: (String) -> Unit) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val dir = ModelCopies.folder(c, tree)
                val graphs = models.keys.filter { graph ->
                    if (restore) assets(graph).all { dir.findFile("chatter-" + asset(c, it).name + ".bin") != null }
                    else installed(c, graph)
                }
                check(graphs.isNotEmpty()) { "Brak kompletnego modelu Chatterbox" }
                val paths = graphs.flatMap { assets(it) }.distinct()
                for (path in paths) {
                    ensureActive()
                    val file = asset(c, path)
                    val name = "chatter-" + file.name + ".bin"
                    val size = sizes.getValue(file.name)
                    if (!restore) {
                        ModelCopies.export(c, dir, file, name, size, null, progress)
                    } else if (file.length() != size) {
                        check(file.parentFile!!.usableSpace > size + 64000000L) { "Brak miejsca na model" }
                        val tmp = File(root(c), "restore.tmp")
                        try {
                            ModelCopies.read(c, checkNotNull(dir.findFile(name))).use { input ->
                                tmp.outputStream().use { out ->
                                    ModelCopies.copyChecked(input, out, size, file.name, progress = progress)
                                }
                            }
                            ensureActive()
                            check(tmp.renameTo(file)) { "Nie udało się zapisać modelu" }
                        } finally { tmp.delete() }
                    }
                }
                check(graphs.all { installed(c, it) })
            }
        }

        private val fitAssets = listOf("onnx/speech_encoder.onnx", "onnx/speech_encoder.onnx_data")
    fun fitReady(c: Context) = fitAssets.all {
        val file = asset(c, it)
        file.length() == sizes.getValue(file.name)
    }
    suspend fun installFitEncoder(c: Context, progress: suspend (String) -> Unit) =
        installAssets(c, fitAssets, progress)

    suspend fun install(c: Context, graph: String, progress: suspend (String) -> Unit) {
        require(graph in models)
        installAssets(c, assets(graph), progress)
    }

private suspend fun installAssets(c: Context, paths: List<String>, progress: suspend (String) -> Unit) = withContext(Dispatchers.IO) {
        lock.withLock {
            paths.forEachIndexed { i, path ->
                val out = asset(c, path)
                val expected = sizes.getValue(out.name)
                if (out.length() == expected) return@forEachIndexed
                check(root(c).usableSpace > expected + 64000000L) { "Brak miejsca na ${out.name}" }
                withContext(Dispatchers.Main) { progress("Pobieranie ${i+1}/${paths.size} • ${out.name}") }
                val temp = File(root(c), "download.tmp")
                val url = URL("https://huggingface.co/onnx-community/chatterbox-multilingual-ONNX/resolve/452d3f434aa592098f1eedac9099f33642ab2da5/$path")
                val connection = url.openConnection().apply { connectTimeout = 20000; readTimeout = 60000 }
                try {
                    connection.getInputStream().use { input ->
                        temp.outputStream().use { sink ->
                            val buffer = ByteArray(65536)
                            while (true) {
                                ensureActive()
                                val n = input.read(buffer)
                                if (n < 0) break
                                sink.write(buffer, 0, n)
                            }
                        }
                    }
                    val size = connection.contentLengthLong
                    check(temp.length() == expected && (size <= 0 || size == temp.length()))
                    if (path == "tokenizer.json") JSONObject(temp.readText()).getJSONObject("model")
                    check(temp.renameTo(out))
                } finally { temp.delete() }
            }
        }
    }

    private fun originals(c: Context, slot: Int) = File(root(c), "recordings-$slot")

    suspend fun voiceBackup(c: Context, uri: Uri, password: String, restore: Boolean): String =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val prefs = c.getSharedPreferences("reader_voice", 0)
                val temp = File(c.cacheDir, "voice-backup-work")
                check(temp.deleteRecursively() && temp.mkdir())
                val data = File(temp, "archive")
                try {
                    if (!restore) {
                        val slots = (0..7).filter { hasVoice(c, it) }
                        check(slots.isNotEmpty()) { "Brak zapisanych głosów" }
                        var recordings = 0
                        DataOutputStream(data.outputStream().buffered()).use { out ->
                            out.writeInt(-100-slots.size) // Version 2: 20 takes, plus saved Multi8 binding.
                            for (slot in slots) {
                                ensureActive()
                                out.writeInt(slot)
                                out.writeUTF(prefs.getString("voiceName-$slot", "").orEmpty().take(40))
                                out.writeUTF(PiperSource.read(c, slot)?.takeIf { it.engine == Multi8.ENGINE }?.voice.orEmpty())
                                val files = listOf(sample(c, slot), profile(c, slot)) +
                                    (0 until VoiceTakes.LIMIT).map { File(originals(c, slot), "recording-$it") }
                                for ((i, file) in files.withIndex()) {
                                    out.writeInt(file.length().toInt())
                                    if (file.isFile) {
                                        if (i >= 2) recordings++
                                        file.inputStream().use { it.copyTo(out, 131072) }
                                    }
                                }
                            }
                        }
                        checkNotNull(c.contentResolver.openOutputStream(uri, "wt")).use { out ->
                            data.inputStream().use { VoiceArchive.seal(it, out, password) }
                        }
                        "Zapisano profile: ${slots.size}, oryginalne nagrania: $recordings"
                    } else {
                        check(!SystemReader.enabled(c)) { "Wyłącz udostępnianie głosu Androidowi" }
                        checkNotNull(c.contentResolver.openInputStream(uri)).use { input ->
                            data.outputStream().use { VoiceArchive.open(input, it, password) }
                        }
                        val names = mutableMapOf<Int, String>()
                        val bindings = mutableMapOf<Int, String>()
                        val buffer = ByteArray(131072)
                        DataInputStream(data.inputStream().buffered()).use { input ->
                            val marker = input.readInt()
                            val version2 = marker in -108..-101
                            val count = if (version2) -marker - 100 else kotlin.math.abs(marker)
                            val recordings = if (marker < 0) VoiceTakes.LIMIT else 3
                            require(count in 1..8)
                            repeat(count) {
                                val slot = input.readInt()
                                require(slot in 0..7 && slot !in names)
                                names[slot] = input.readUTF().take(40)
                                if (version2) {
                                    val binding = input.readUTF()
                                    if (binding.isNotEmpty()) {
                                        require(Multi8.validBinding(binding)) { "Nieprawidłowy profil Multi8 w kopii" }
                                        bindings[slot] = binding
                                    }
                                }
                                val dir = File(temp, "slot-$slot")
                                check(dir.mkdir())
                                for (i in 0 until (2 + recordings)) {
                                    var left = input.readInt()
                                    when (i) {
                                        0 -> require(left in 288000..VoiceTakes.MAX_BYTES && left % 4 == 0)
                                        1 -> require(left in 0..8400000)
                                        else -> require(left in 0..32000000)
                                    }
                                    if (left == 0) continue
                                    File(dir, "recording-${i-2}").outputStream().use { out ->
                                        while (left > 0) {
                                            ensureActive()
                                            val n = minOf(left, buffer.size)
                                            input.readFully(buffer, 0, n)
                                            out.write(buffer, 0, n)
                                            left -= n
                                        }
                                    }
                                }
                            }
                            require(input.read() == -1)
                        }
                        var restored = 0
                        for ((slot, name) in names) {
                            if (hasVoice(c, slot)) continue
                            check(!SystemReader.enabled(c))
                            val dir = File(temp, "slot-$slot")
                            val pcm = File(dir, "recording--2")
                            val encoded = File(dir, "recording--1")
                            val bytes = pcm.readBytes()
                            VoiceTakes.unpack(bytes).forEach { ensureActive() }
                            VoiceProfileStore.erase(profile(c, slot))
                            if (encoded.exists()) {
                                if (VoiceProfileStore.load(encoded, bytes) != null) check(encoded.renameTo(profile(c, slot)))
                                else encoded.delete()
                            }
                            check(originals(c, slot).deleteRecursively() && dir.renameTo(originals(c, slot)))
                            check(File(originals(c, slot), pcm.name).renameTo(sample(c, slot)))
                            c.getSharedPreferences("reader_voice",0).edit().remove("dsp-$slot").apply()
                    revisions[slot]++
                            prefs.edit().putString("voiceName-$slot", name).apply()
                            bindings[slot]?.let { PiperSource.save(c, slot, PiperSource(Multi8.ENGINE, it)) }
                            restored++
                        }
                        "Przywrócono profile: $restored. Pominięto zajęte: ${names.size - restored}"
                    }
                } finally { temp.deleteRecursively() }
            }
        }

    suspend fun reference(c: Context, uri: Uri?) = references(c, listOfNotNull(uri), true)

    suspend fun references(c: Context, uris: List<Uri>, clean: Boolean, emptySlot: Int? = null, expectedSlot: Int? = null, append: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            check(!SystemReader.enabled(c)) { "Wyłącz udostępnianie głosu przed zmianą" }
            val slot = c.readerStyle().slot
            check(expectedSlot == null || expectedSlot == slot) { "Zmieniono profil. Wybierz nagranie ponownie." }
            var fallback = false
            if (emptySlot != null) check(slot == emptySlot && !hasVoice(c, slot)) { "Wybierz pusty profil" }
            if (append) require(uris.isNotEmpty() && expectedSlot == slot && hasVoice(c, slot)) {
                "Wybierz istniejący profil i nowe nagrania"
            }
            if (uris.isEmpty()) {
                PiperLibrary.erase(c, slot)
                check(originals(c, slot).deleteRecursively()) { "Nie udało się usunąć nagrań" }
                VoiceProfileStore.erase(profile(c, slot))
                check(!sample(c, slot).exists() || sample(c, slot).delete())
                c.getSharedPreferences("reader_voice",0).edit().remove("dsp-$slot").apply()
                    revisions[slot]++
                return@withLock false
            }
            require(uris.distinct().size == uris.size) { "Wybierz różne pliki" }
            require(uris.size <= VoiceTakes.LIMIT) { "Wybierz do 20 próbek tej samej osoby" }
            val previous = if (append) VoiceTakes.unpack(sample(c, slot).readBytes()) else emptyList()
            require(previous.size + uris.size <= VoiceTakes.LIMIT) {
                "Profil zawiera ${previous.size} nagrań. Wolnych miejsc: ${VoiceTakes.LIMIT - previous.size}."
            }
            val clips = mutableListOf<FloatArray>()
            val pending = File(root(c), "new-recordings")
            check(pending.deleteRecursively() && pending.mkdir())
            try {
                for ((index, uri) in uris.withIndex()) {
                    val raw = File(pending, "recording-$index")
                    val pcm = File(root(c), "stage.f32")
                    try {
                        checkNotNull(c.contentResolver.openInputStream(uri)) { "Brak dostępu do pliku WAV" }.use { input ->
                            raw.outputStream().use { out ->
                                val buffer = ByteArray(32768)
                                while (true) {
                                    ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    check(raw.length() + n <= 32000000) { "Plik przekracza 32 MB" }
                                    out.write(buffer, 0, n)
                                }
                            }
                        }
                        fun decode(resampler: String) = FFmpegKit.executeWithArguments(arrayOf("-nostdin","-y","-protocol_whitelist","file",
                            "-i",raw.path,"-vn","-t", "20", "-ac","1","-af",
                            (if (clean) "highpass=f=65,afftdn=nr=8:nf=-40:tn=1,silenceremove=start_periods=1:start_duration=0.08:start_threshold=-48dB:start_silence=0.1," else "") +
                            "aresample=24000$resampler,afade=t=in:d=0.01",
                            "-f","f32le",pcm.path))
                        fun nativeClip(): FloatArray? {
                            val first = decode(":resampler=soxr:precision=28")
                            val result = if (ReturnCode.isSuccess(first.returnCode)) first else decode("")
                            if (!ReturnCode.isSuccess(result.returnCode) || pcm.length() !in 288000L..1920000L) return null
                            val buffer = ByteBuffer.wrap(pcm.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                            return FloatArray(buffer.remaining()).also { buffer.get(it) }.takeIf { it.hasReaderSignal() }
                        }
                        val decoded = try { nativeClip() }
                        catch (e: CancellationException) { throw e }
                        catch (_: LinkageError) { null }
                        catch (_: Exception) { null }
                        ensureActive()
                        val values = decoded ?: try {
                            fallback = true
                            ReaderWave.reference(raw)
                        } catch (e: IllegalArgumentException) {
                            error("Nie udało się odczytać próbki. Wybierz WAV PCM 16, 24 lub 32 bity, minimum 3 sekundy. " +
                                (e.message?.takeUnless { it == "Failed requirement." } ?: ""))
                        }
                        check(values.hasReaderSignal()) {
                            "Próbka zawiera ciszę lub nieprawidłowy sygnał"
                        }
                        clips.add(values)
                    } finally { pcm.delete() }
                }
                ensureActive()
                check(!SystemReader.enabled(c) && c.readerStyle().slot == slot)
                val stage = File(root(c), "joined.f32")
                try {
                    stage.writeBytes(VoiceTakes.extend(previous, clips))
                    check(PiperQuality.entries.none { PiperLibrary.installed(c, slot, it) }) { "Profil zawiera modele Piper. Wybierz pusty profil lub świadomie usuń dotychczasowy głos." }
                    ensureActive()
                    if (append) {
                        val dir = originals(c, slot)
                        check(dir.isDirectory || dir.mkdirs()) { "Brak katalogu nagrań" }
                        val moved = mutableListOf<File>()
                        try {
                            for (i in clips.indices) {
                                val dest = File(dir, "recording-${previous.size + i}")
                                check(!dest.exists() && File(pending, "recording-$i").renameTo(dest)) {
                                    "Nie udało się dodać nagrania. Zachowano poprzedni profil."
                                }
                                moved.add(dest)
                            }
                            ensureActive()
                            VoiceProfileStore.erase(profile(c, slot))
                            check(stage.renameTo(sample(c, slot))) { "Nie udało się rozszerzyć profilu" }
                            c.getSharedPreferences("reader_voice",0).edit().remove("dsp-$slot").apply()
                    revisions[slot]++
                        } catch (e: Throwable) {
                            moved.forEach { it.delete() }
                            throw e
                        }
                        return@withLock fallback
                    }
                    VoiceProfileStore.erase(profile(c, slot))
                    check(stage.renameTo(sample(c, slot))) { "Nie udało się zapisać profilu głosu" }
                    PiperSource.save(c, slot, null)
                    c.getSharedPreferences("reader_voice",0).edit().remove("dsp-$slot").apply()
                    revisions[slot]++
                    check(originals(c, slot).deleteRecursively() && pending.renameTo(originals(c, slot))) {
                        "Zapisano próbkę, ale zabrakło miejsca na nagrania"
                    }
                } finally { stage.delete() }
            } finally { pending.deleteRecursively() }
            fallback
        }
    }

    private fun tokenize(json: JSONObject, text: String, language: String): LongArray {
        val model = json.getJSONObject("model")
        val vocab = model.getJSONObject("vocab")
        val merges = model.getJSONArray("merges")
        val rank = HashMap<String, Int>()
        for (i in 0 until merges.length()) {
            val pair = merges.optJSONArray(i)
            rank[if (pair == null) merges.getString(i) else pair.getString(0)+" "+pair.getString(1)] = i
        }
        val added = json.getJSONArray("added_tokens")
        for (i in 0 until added.length()) {
            val item = added.getJSONObject(i)
            vocab.put(item.getString("content"), item.getInt("id"))
        }
        val ids = chatterTextIds(text, language, rank) { token ->
            if (vocab.has(token)) vocab.getLong(token) else null
        }
        val processor = json.optJSONObject("post_processor")?.optJSONArray("single")
        if (processor != null) {
            val sequence = ids.toList()
            ids.clear()
            for (i in 0 until processor.length()) {
                val special = processor.getJSONObject(i).optJSONObject("SpecialToken")
                if (special == null) ids.addAll(sequence) else {
                    val mapped = json.getJSONObject("post_processor").getJSONObject("special_tokens")
                        .getJSONObject(special.getString("id")).getJSONArray("ids")
                    for (j in 0 until mapped.length()) ids.add(mapped.getLong(j))
                }
            }
        }
        return ids.toLongArray()
    }

    private val env by lazy { OrtEnvironment.getEnvironment() }
    private fun longs(values: LongArray) = OnnxTensor.createTensor(env, LongBuffer.wrap(values),
        longArrayOf(1, values.size.toLong()))
    private fun floats(values: FloatArray, vararg dims: Long) =
        OnnxTensor.createTensor(env, FloatBuffer.wrap(values), dims)
    private fun OrtSession.Result.tensor(i: Int) = get(i) as OnnxTensor
    private fun OnnxTensor.samples(): FloatArray {
        val buffer = floatBuffer
        return FloatArray(buffer.remaining()).also { buffer.get(it) }
    }
    class EncodedVoice(private val tensors: List<OnnxTensor>, private val owner: OrtSession.Result?) : AutoCloseable {
        fun tensor(i: Int) = tensors[i]
        override fun close() {
            if (owner != null) owner.close() else tensors.forEach { it.close() }
        }
        fun blocks() = tensors.mapIndexed { i, tensor ->
            val bytes = if (i == 1) {
                val data = tensor.longBuffer
                ByteBuffer.allocate(data.remaining() * 8).order(ByteOrder.LITTLE_ENDIAN).apply {
                    asLongBuffer().put(data)
                }
            } else {
                val data = tensor.floatBuffer
                ByteBuffer.allocate(data.remaining() * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
                    asFloatBuffer().put(data)
                }
            }
            VoiceBlock(tensor.info.shape, bytes.array())
        }
    }

    private fun restore(blocks: List<VoiceBlock>): EncodedVoice? {
        val tensors = mutableListOf<OnnxTensor>()
        try {
            blocks.forEachIndexed { i, block ->
                val data = ByteBuffer.wrap(block.data).order(ByteOrder.LITTLE_ENDIAN)
                tensors.add(if (i == 1) OnnxTensor.createTensor(env, data.asLongBuffer(), block.shape)
                    else OnnxTensor.createTensor(env, data.asFloatBuffer(), block.shape))
            }
            return EncodedVoice(tensors, null)
        } catch (_: Exception) {
            tensors.forEach { it.close() }
            return null
        }
    }

    private fun open(c: Context, graph: String, style: ReaderStyle, probe: QnnProbe? = null, profilePrefix: String? = null): OrtSession {
        return OrtSession.SessionOptions().use { options ->
            // Variable KV lengths and one-shot audio graphs do not need retained CPU pools.
            options.setCPUArenaAllocator(false)
            options.setMemoryPatternOptimization(false)
            options.setIntraOpNumThreads(style.threads.coerceIn(1, 4))
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
            if (style.backend == "XNNPACK") {
                options.setIntraOpNumThreads(1)
                options.addConfigEntry("session.intra_op.allow_spinning", "0")
                options.addXnnpack(mapOf("intra_op_num_threads" to style.threads.coerceIn(1, 4).toString()))
            }
            if (graph == "speech_encoder" || graph == "conditional_decoder") {
                when (style.backend) {
                    in QnnHtp.backends -> {
                        QnnHtp.register(options, style.backend)
                        requireNotNull(probe).start(options)
                    }
                    "NNAPI" -> options.addNnapi()
                    "PAD" -> options.addNnapi(java.util.EnumSet.of(ai.onnxruntime.providers.NNAPIFlags.CPU_DISABLED))
                }
            }
            if (profilePrefix != null) options.enableProfiling(profilePrefix)
            env.createSession(asset(c, "$graph.onnx").path, options)
        }
    }

    // Access only under lock. A failing graph does not disable the other one.
    private val retryAt = mutableMapOf<String, Long>()
    private suspend fun <T> voiceStage(c: Context, graph: String, style: ReaderStyle,
        trace: MutableList<String>, diagnosticRun: Boolean, allowBenchmark: Boolean, run: (OrtSession) -> T): T {
        val label = if (graph == "speech_encoder") "wejście" else "wyjście"
        val prefs = c.getSharedPreferences("reader_voice", 0)
        val cacheKey = "race-v4-${BuildConfig.VERSION_CODE}-$graph-${style.slot}-${style.threads}"
        fun execute(id: String): T {
            val probe = if (id in QnnHtp.backends) QnnProbe(c.cacheDir) else null
            try {
                // QNN's verifier already owns the session profiler.
                val prefix = if (diagnosticRun && probe == null && (probeSettings?.getBoolean("operator_profiling") ?: prefs.getBoolean("operator_profiling", true)))
                    File(c.cacheDir, "ort-$graph-" + java.util.UUID.randomUUID()).path else null
                return open(c, graph, style.copy(backend = id), probe, prefix).use { session ->
                    val result = try { run(session) } finally {
                        if (prefix != null) finishOperatorProfile(session, "$graph/$id", trace)
                    }
                    try {
                        probe?.verify(session)
                        if (result is FloatArray) require(result.isNotEmpty() && result.all { it.isFinite() })
                        result
                    } catch (e: Exception) {
                        (result as? AutoCloseable)?.close()
                        throw e
                    }
                }
            } finally { probe?.close() }
        }
        var mode = style.backend
        if (mode == "AUTO") {
            val cached = if (probeSettings != null) probeSettings?.getString(cacheKey) else prefs.getString(cacheKey, null)
            if (cached != null) mode = cached
            else if (!allowBenchmark) mode = "CPU" // Android TTS must not wait for calibration.
            else {
                val race = BackendRace()
                val variants = listOf("CPU", "PAD", "NNAPI") +
                    (if (OrtEnvironment.getAvailableProviders().any { it.name == "XNNPACK" }) listOf("XNNPACK") else emptyList()) + (if (QnnHtp.available()) QnnHtp.backends.keys.toList() else emptyList())
                val failed = mutableSetOf<String>()
                var best: T? = null
                var bestId: String? = null
                var bestNs = Long.MAX_VALUE
                try {
                    for (id in variants) {
                        currentCoroutineContext().ensureActive()
                        val snapshot = PadSnapshot.read(c)
                        if (snapshot.low || (snapshot.thermal ?: 0) >= 3) break
                        try {
                            val start = System.nanoTime()
                            val value = execute(id)
                            val elapsed = System.nanoTime() - start
                            race.record(id, elapsed)
                            if (elapsed < bestNs) {
                                (best as? AutoCloseable)?.close()
                                best = value
                                bestId = id
                                bestNs = elapsed
                            } else {
                                (value as? AutoCloseable)?.close()
                            }
                        } catch (e: Exception) {
                            if (!QnnHtp.retryable(e)) throw e
                            failed.add(id)
                        }
                    }
                    currentCoroutineContext().ensureActive()
                    trace.add("$label • " + race.summary() +
                        if (failed.isEmpty()) "" else " • pominięto " + failed.joinToString())
                    val winner = best
                    val winnerId = bestId
                    if (winner != null && winnerId != null) {
                        if (probeSettings != null) probeSettings?.putString(cacheKey, winnerId)
                        else prefs.edit().putString(cacheKey, winnerId).apply()
                        trace.add("$label: " + (QnnHtp.labels[winnerId] ?: if (winnerId == "CPU") "CPU" else if (winnerId == "XNNPACK") "żądanie XNNPACK" else "żądanie NNAPI"))
                        best = null
                        return winner
                    }
                    mode = "CPU"
                } finally {
                    (best as? AutoCloseable)?.close()
                }
            }
        }
        val candidates = when (mode) {
            in QnnHtp.backends -> if (QnnHtp.available()) listOf(mode, "PAD") else listOf("PAD")
            "NNAPI", "PAD", "XNNPACK" -> listOf(mode)
            else -> emptyList()
        }
        for (backend in candidates) {
            val key = backend + graph
            if (android.os.SystemClock.elapsedRealtime() < (retryAt[key] ?: 0L)) continue
            currentCoroutineContext().ensureActive()
            try {
                val result = execute(backend)
                val provider = QnnHtp.labels[backend] ?: if (backend == "XNNPACK") "żądanie XNNPACK" else "żądanie NNAPI"
                trace.add("$label: $provider")
                return result
            } catch (e: Exception) {
                if (!QnnHtp.retryable(e)) throw e
                if (style.backend == "AUTO") {
                    if (probeSettings != null) probeSettings?.putString(cacheKey, "CPU")
                    else prefs.edit().putString(cacheKey, "CPU").apply()
                }
                retryAt[key] = android.os.SystemClock.elapsedRealtime() + 120000L
            }
        }
        currentCoroutineContext().ensureActive()
        trace.add("$label: CPU")
        return execute("CPU")
    }

    suspend fun <T> withSource(c: Context, slot: Int, block: suspend (ByteArray) -> T): T =
        lock.withLock {
            check(slot in 0..7 && sample(c, slot).isFile) { "Brak nagrań w profilu" }
            block(sample(c, slot).readBytes())
        }

    private suspend fun speakerProfile(c: Context, session: Session, style: ReaderStyle, selected: ReaderStyle,
        trace: MutableList<String>, options: OrtSession.RunOptions?, progress: ((String) -> Unit)?): EncodedVoice =
        session.speakers.acquire(style.slot, revisions[style.slot]) {
            val source = sample(c, style.slot).readBytes()
            val saved = profile(c, style.slot)
            val cached = VoiceProfileStore.load(saved, source)?.let { restore(it) }
            if (cached != null) {
                trace.add("profil z urządzenia")
                cached
            } else {
                session.cool()
                progress?.invoke("Analiza próbki głosu")
                val takes = VoiceTakes.unpack(source)
                val worker = currentCoroutineContext()
                val encoderStyle = if (selected.backend == "AUTO" && takes.size > 3) {
                    val key = "race-v4-${BuildConfig.VERSION_CODE}-speech_encoder-${selected.slot}-${selected.threads}"
                    val measured = probeSettings?.getString(key) ?: c.getSharedPreferences("reader_voice", 0).getString(key, null)
                    selected.copy(backend = measured ?: "CPU")
                } else selected
                val voice = voiceStage(c, "speech_encoder", encoderStyle, trace, progress != null, session.allowBenchmark) { encoder ->
                    fun encode(clip: FloatArray): EncodedVoice {
                        worker.ensureActive()
                        val result = floats(clip, 1L, clip.size.toLong()).use {
                            encoder.run(mapOf("audio_values" to it), options)
                        }
                        return try { EncodedVoice(List(4) { result.tensor(it) }, result) }
                            catch (e: Exception) { result.close(); throw e }
                    }
                    if (takes.size == 1 && source.size <= 960000) encode(takes.first()) else {
                        var reference: List<VoiceBlock>? = null
                        val vectors = takes.mapIndexed { i, clip ->
                            val windows = VoiceTakes.windows(clip)
                            val parts = windows.mapIndexed { j, part ->
                                progress?.invoke("Nagranie ${i+1}/${takes.size} • część ${j+1}/${windows.size}")
                                worker.ensureActive()
                                if (!part.hasReaderSignal()) null else encode(part).use { voice ->
                                    // Keep tokens and aligned features from one continuous prompt.
                                    if (reference == null) reference = voice.blocks()
                                    voice.tensor(2).samples()
                                }
                            }.filterNotNull()
                            require(parts.isNotEmpty()) { "Brak sygnału w nagraniu ${i+1}" }
                            if (parts.size == 1) parts.single() else VoiceTakes.average(parts)
                        }
                        progress?.invoke("Łączenie cech głosu")
                        val blocks = checkNotNull(reference)
                        val mean = if (vectors.size == 1) vectors.single() else VoiceTakes.average(vectors)
                        require(blocks[2].data.size == mean.size * 4)
                        ByteBuffer.wrap(blocks[2].data).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().put(mean)
                        checkNotNull(restore(blocks)) { "Nie udało się połączyć cech głosu" }
                    }
                }
                trace.add("nagrania: ${takes.size}, ${source.size / 96} ms")
                try {
                    VoiceProfileStore.save(saved, source, voice.blocks())
                    trace.add("zapisano analizę")
                } catch (_: Exception) { trace.add("profil tylko w sesji") }
                voice
            }
        }

    suspend fun fitMulti8(c: Context, slot: Int, progress: (String) -> Unit) =
        fitMulti8Profile(c,slot,progress,null)

    suspend fun fitMulti8Profile(c: Context, slot: Int, progress: (String) -> Unit,
        preview: ((DoubleArray) -> Unit)?) = withContext(Dispatchers.Default) {
        val revision = lock.withLock {
            check(hasVoice(c, slot) && fitReady(c)) { "Dodaj nagrania i pobierz enkoder dopasowania barwy" }
            revisions[slot]
        }
        // Release Piper before opening the speech encoder on memory-constrained devices.
        val voices = Multi8.candidates(c, progress)
        lock.withLock {
            check(revision == revisions[slot] && !SystemReader.enabled(c)) { "Zmieniono profil" }
            val style = ReaderStyle(slot = slot, backend = "CPU")
            val target = Session(false).use { session ->
                speakerProfile(c, session, style, style, mutableListOf(), null, progress).tensor(2).samples()
            }
            val vectors = open(c, "speech_encoder", style).use { encoder ->
                voices.mapIndexed { index, clip ->
                    ensureActive()
                    progress("Porównanie z profilem • ${index+1}/8")
                    floats(clip, 1L, clip.size.toLong()).use { audio ->
                        encoder.run(mapOf("audio_values" to audio)).use { result ->
                            result.tensor(2).samples()
                        }
                    }
                }
            }
            ensureActive()
            check(!SystemReader.enabled(c) && c.readerStyle().slot == slot) { "Zmieniono profil" }
            val scores = vectors.map { voiceCosine(target, it) }
            val best = scores.indices.maxByOrNull { scores[it] }!!
            var blend: DoubleArray? = null
            val validation = try {
                progress("Uczenie wag ośmiu mówców")
                val fitted = multi8Fit(vectors, target)
                val test = "W niedzielę zrobimy zakupy. Czy masz jeszcze trochę czasu?"
                progress("Sprawdzanie barwy na nowym zdaniu")
                val base = Multi8.audio(c, test, best)
                ensureActive()
                val mixed = Multi8.audio(c, test, best, fitted)
                val quality = open(c, "speech_encoder", style).use { encoder ->
                    listOf(base, mixed).map { clip ->
                        ensureActive()
                        floats(clip, 1L, clip.size.toLong()).use { audio ->
                            encoder.run(mapOf("audio_values" to audio)).use { result ->
                                voiceCosine(target, result.tensor(2).samples())
                            }
                        }
                    }
                }
                if (quality[1] > quality[0] + 0.005) blend = fitted
                String.format(java.util.Locale.ROOT, "Próba kontrolna • głos %.3f, mieszanka %.3f. ",
                    quality[0], quality[1])
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { "Pominięto mieszankę • ${e.message?.take(100)}. " }
            catch (_: LinkageError) { "Brak obsługi mieszanki w ONNX. " }
            ensureActive()
            check(!SystemReader.enabled(c) && c.readerStyle().slot == slot)
            if (preview == null) Multi8.activate(c, slot, best, blend)
            else preview(blend ?: DoubleArray(8) { if (it == best) 1.0 else 0.0 })
            scores to (validation + if (blend == null) "Wybrano pojedynczy głos." else if (preview == null) "Zapisano wyuczone wagi mieszanki." else "Dopasowano proporcje.")
        }
    }

    suspend fun speakerTarget(c: Context, slot: Int, bytes: ByteArray): FloatArray = lock.withLock {
        val data = checkNotNull(VoiceProfileStore.load(profile(c,slot),bytes)) {
            "Najpierw przygotuj profil Chatterbox z tych nagrań"
        }[2].data
        FloatArray(data.size/4).also {
            ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(it)
            voiceCosine(it,it)
        }
    }

    suspend fun scoreClips(c: Context, target: FloatArray, clips: List<FloatArray>): DoubleArray = lock.withLock {
        open(c, "speech_encoder", ReaderStyle(backend = "CPU")).use { encoder ->
            val worker = currentCoroutineContext()
            DoubleArray(clips.size) { i ->
                worker.ensureActive()
                val clip = clips[i]
                floats(clip, 1L, clip.size.toLong()).use { audio ->
                    encoder.run(mapOf("audio_values" to audio)).use {
                        voiceCosine(target,it.tensor(2).samples())
                    }
                }
            }
        }
    }

    suspend fun vector(c: Context, samples: FloatArray): FloatArray = lock.withLock {
        val clip = samples.copyOf(minOf(samples.size, 240000))
        open(c, "speech_encoder", ReaderStyle(backend = "CPU")).use { encoder ->
            floats(clip, 1L, clip.size.toLong()).use { audio ->
                encoder.run(mapOf("audio_values" to audio)).use { it.tensor(2).samples() }
            }
        }
    }

    // Default reader: direct Multi8 only. The legacy Chatterbox route remains available in source.
    suspend fun readSelected(c: Context, text: String, output: File, session: Session,
        language: String, graph: String, style: ReaderStyle) {
        check(language == "pl") { "Multi8 obsługuje język polski" }
        val started = android.os.SystemClock.elapsedRealtime()
        val (rawPcm, provider) = Multi8.render(c, session.multi8, text, style, session.bindings)
        val wave = trimPiperSilence(rawPcm,Multi8.RATE,style.sentenceGap)
        writeVoiceWave(wave, output, Multi8.RATE)
        val elapsed = android.os.SystemClock.elapsedRealtime() - started
        diagnostic.value = String.format(java.util.Locale.ROOT,
            "Piper Multi8 • %s • %d ms • %.2f s • RTF %.2f", provider, elapsed, wave.size / Multi8.RATE.toDouble(),
            elapsed * Multi8.RATE / (1000.0 * wave.size))
    }

    @Suppress("unused")
    private suspend fun readSelectedLegacy(c: Context, text: String, output: File, session: Session,
        language: String, graph: String, style: ReaderStyle) {
        val source = PiperSource.read(c, style.slot)
        if (source != null) {
            check(language == "pl") { "Konwersja Piper wymaga języka polskiego" }
            check(hasVoice(c, style.slot)) { "Brak nagrań w profilu" }
            val start = android.os.SystemClock.elapsedRealtime()
            val audio = source.audio(c, text)
            renderCore(c, text, output, session, language, graph, style, null, null, audio, start, source)
            return
        }
        val q = PiperLibrary.selected(c, style.slot)
        if (q == null) {
            render(c, text, output, session, language, graph, style)
            return
        }
        check(language == "pl") { "Ten głos Piper obsługuje język polski" }
        withContext(Dispatchers.Default) {
            val start = android.os.SystemClock.elapsedRealtime()
            val key = "${style.slot}/$q"
            session.piper.run(key, { PiperLibrary.open(c, style.slot, q) }) { piper ->
                val pcm = piper.speak(text)
                ensureActive()
                writeVoiceWave(pcm, output)
                diagnostic.value = "Piper $q • " + synthesisReport(android.os.SystemClock.elapsedRealtime() - start, pcm.size)
            }
        }
    }

    suspend fun playReference(c: Context, slot: Int) {
        val file = File.createTempFile("voice-preview-", ".wav", c.cacheDir)
        try {
            val clips = withContext(Dispatchers.IO) { VoiceTakes.unpack(sample(c, slot).readBytes()) }
            val player = StudioPlayback()
            for (index in clips.indices) {
                withContext(Dispatchers.IO) { writeVoiceWave(clips[index], file) }
                player.playFile(file) {}
            }
        } finally { file.delete() }
    }

    // Diagnostic probes only: aggregate operator events without retaining the JSON in RAM.
    private fun finishOperatorProfile(session: OrtSession, graph: String, trace: MutableList<String>) {
        var file: File? = null
        try {
            file = File(session.endProfiling())
            val totals = mutableMapOf<String, Pair<Long, Long>>()
            file.reader().use { source ->
                android.util.JsonReader(source).use { reader ->
                    reader.beginArray()
                    while (reader.hasNext()) {
                        var category = ""
                        var provider = ""
                        var duration = 0L
                        reader.beginObject()
                        while (reader.hasNext()) {
                            when (reader.nextName()) {
                                "cat" -> category = reader.nextString()
                                "dur" -> duration = reader.nextLong()
                                "args" -> {
                                    reader.beginObject()
                                    while (reader.hasNext()) {
                                        if (reader.nextName() == "provider") provider = reader.nextString()
                                        else reader.skipValue()
                                    }
                                    reader.endObject()
                                }
                                else -> reader.skipValue()
                            }
                        }
                        reader.endObject()
                        if (category == "Node" && provider.isNotBlank()) {
                            val old = totals[provider] ?: (0L to 0L)
                            totals[provider] = (old.first + 1L) to (old.second + duration.coerceAtLeast(0L))
                        }
                    }
                    reader.endArray()
                }
            }
            trace.add("$graph: profil operatorów " + if (totals.isEmpty()) "brak danych" else
                totals.entries.joinToString { (provider, stats) -> "$provider: ${stats.first} zdarzeń, ${stats.second} µs" })
        } catch (e: Exception) {
            trace.add("$graph: profil niedostępny (${e.javaClass.simpleName})")
        } finally {
            file?.delete()
        }
    }

    private suspend fun generate(c: Context, session: Session, encoded: EncodedVoice, text: LongArray, graph: String, style: ReaderStyle, options: OrtSession.RunOptions?, progress: ((String) -> Unit)?, trace: MutableList<String>): LongArray {
        val tokens = LongArray(501).apply { this[0] = 6561L }
        var tokenCount = 1
        val seen = java.util.BitSet().apply { set(6561) }
        val width = encoded.tensor(0).info.shape.last()
        require(width in 1..Int.MAX_VALUE.toLong()) { "Nieprawidłowa szerokość osadzeń Chatterbox" }
        val cacheNames = Array(60) { i ->
            val kind = if (i % 2 == 0) "key" else "value"
            "past_key_values.${i/2}.$kind"
        }
        var previous: OrtSession.Result? = null
        var length = 0
        var maskValues: LongBuffer? = null
        fun profilePrefix(name: String): String? = if (progress != null &&
            (probeSettings?.getBoolean("operator_profiling") ?: c.getSharedPreferences("reader_voice", 0).getBoolean("operator_profiling", true)))
            File(c.cacheDir, "ort-$name-" + java.util.UUID.randomUUID()).path else null
        val embedProfile = profilePrefix("embed")
        val modelProfile = profilePrefix(graph)
        val reusable = progress == null && graph in setOf("language_model_q4", "language_model_q4f16")
        val key = if (reusable) "$graph/${style.backend}/${style.threads}" else null
        try {
            progress?.invoke("Wczytywanie osadzeń tekstu")
            session.embeddings.run(key, { open(c, "embed_tokens", style, profilePrefix = embedProfile) }) { embed ->
                try {
                progress?.invoke("Wczytywanie modelu językowego")
                session.generator.run(key, { open(c, graph, style, profilePrefix = modelProfile) }) { model ->
                    try {
                    val inputInfo = model.inputInfo
                    fun inputType(name: String) = (inputInfo.getValue(name).info as TensorInfo).type
                    val embeddingType = inputType("inputs_embeds")
                    val cacheType = inputType(cacheNames.first())
                    fun typed(values: FloatArray, type: OnnxJavaType, vararg dims: Long): OnnxTensor {
                        if (type == OnnxJavaType.FLOAT) return floats(values, *dims)
                        require(type == OnnxJavaType.FLOAT16) { "Nieobsługiwany typ modelu: $type" }
                        val half = ShortArray(values.size) { android.util.Half.toHalf(values[it]) }
                        return OnnxTensor.createTensor(env, ShortBuffer.wrap(half), dims, type)
                    }
                    floats(floatArrayOf(style.emotion), 1).use { strength ->
                        typed(FloatArray(0), cacheType, 1, 16, 0, 64).use { empty ->
                            val limit = if (progress == null) 500 else PROBE_STEPS
                            val inputs = HashMap<String, OnnxTensor>(64)
                            val embedInputs = HashMap<String, OnnxTensor>(4)
                            embedInputs["exaggeration"] = strength
                            val singleInput = LongArray(1)
                            val singlePosition = LongArray(1)
                            val generationMemory = android.app.ActivityManager.MemoryInfo()
                            val generationManager = c.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                            for (step in 0 until limit) {
                                if (step % 8 == 0) {
                                    generationManager.getMemoryInfo(generationMemory)
                                    check(!generationMemory.lowMemory && generationMemory.availMem > generationMemory.threshold) {
                                        "Generacja Chatterbox przerwana z powodu niedoboru RAM"
                                    }
                                }
                                progress?.invoke("Generowanie mowy • krok ${step + 1} z maks. $limit")
                                currentCoroutineContext().ensureActive()
                                singleInput[0] = tokens[tokenCount - 1]
                                singlePosition[0] = step.toLong()
                                val input = if (step == 0) text else singleInput
                                val positions = if (step > 0) singlePosition
                                    else LongArray(input.size) { if (input[it] >= 6561L) 0L else it - 1L }
                                fun infer(embeddings: OnnxTensor, count: Int): OrtSession.Result {
                                    require(count > 0 && length <= Int.MAX_VALUE - count) { "Nieprawidłowa długość kontekstu Chatterbox" }
                                    length += count
                                    // Grow only on prefill. Each later step adds one position.
                                    val maskData = maskValues?.takeIf { it.capacity() >= length }
                                        ?: ByteBuffer.allocateDirect(Math.multiplyExact(Math.addExact(length, 500), 8))
                                            .order(ByteOrder.nativeOrder()).asLongBuffer().also { data ->
                                                while (data.hasRemaining()) data.put(1L)
                                                data.rewind()
                                                maskValues = data
                                            }
                                    val view = maskData.duplicate()
                                    view.limit(length)
                                    return OnnxTensor.createTensor(env, view.slice(), longArrayOf(1L, length.toLong())).use { mask ->
                                        inputs["inputs_embeds"] = embeddings
                                        inputs["attention_mask"] = mask
                                        for (i in cacheNames.indices) {
                                            inputs[cacheNames[i]] = previous?.tensor(i+1) ?: empty
                                        }
                                        model.run(inputs, options)
                                    }
                                }
                                val next = longs(input).use { ids -> longs(positions).use { pos ->
                                    embedInputs["input_ids"] = ids
                                    embedInputs["position_ids"] = pos
                                    embed.run(embedInputs, options).use { result ->
                                        val vector = result.tensor(0)
                                        val shape = vector.info.shape
                                        if (step > 0 && shape.size == 3 && shape[0] == 1L &&
                                            shape[1] == 1L && shape[2] == width &&
                                            vector.info.type == embeddingType) {
                                            // Keep the embedding result alive through synchronous inference.
                                            infer(vector, 1)
                                        } else {
                                            val samples = vector.samples()
                                            val values = if (step == 0) encoded.tensor(0).samples() + samples else samples
                                            require(width > 0 && width <= Int.MAX_VALUE && values.isNotEmpty() &&
                                                values.size % width.toInt() == 0) { "Nieprawidłowy wymiar osadzeń Chatterbox" }
                                            val count = values.size / width.toInt()
                                            typed(values, embeddingType, 1, count.toLong(), width).use { infer(it, count) }
                                        }
                                    }
                                } }
                                // Transfer ownership before closing the old cache, so the new result
                                // is still released by finally if closing the old result fails.
                                val old = previous
                                previous = next
                                old?.close()
                                val logits = next.tensor(0)
                                val vocabulary = logits.info.shape.last()
                                require(vocabulary in 1..Int.MAX_VALUE.toLong()) { "Nieprawidłowy słownik Chatterbox" }
                                val size = vocabulary.toInt()
                                val scores = logits.floatBuffer
                                require(size > 0 && scores.limit() >= size) { "Nieprawidłowy rozmiar logitów Chatterbox" }
                                val offset = scores.limit() - size
                                var best = -1
                                var bestScore = Float.NEGATIVE_INFINITY
                                for (index in 0 until size) {
                                    val value = scores.get(offset + index)
                                    if (!value.isFinite()) continue
                                    val score = if (!seen.get(index)) value else if (value < 0) value * 1.2f else value / 1.2f
                                    if (best == -1 || score > bestScore) {
                                        best = index
                                        bestScore = score
                                    }
                                }
                                check(best >= 0) { "Brak skończonych wyników modelu Chatterbox" }
                                if (best == 6562) break
                                check(tokenCount < 500) { "Podziel tekst na krótsze zdania" }
                                tokens[tokenCount++] = best.toLong()
                                seen.set(best)
                            }
                        }
                    }
                    } finally {
                        // Release KV cache even on cancellation or inference failure.
                        val last = previous
                        previous = null
                        last?.close()
                        if (modelProfile != null) finishOperatorProfile(model, graph, trace)
                    }
                }
                } finally {
                    if (embedProfile != null) finishOperatorProfile(embed, "embed_tokens", trace)
                }
            }
        } finally { previous?.close() }
        check(tokenCount in 2..500) { "Podziel tekst na krótsze zdania" }
        return tokens.copyOfRange(1, tokenCount)
    }

    suspend fun render(c: Context, text: String, output: File, session: Session, language: String = "pl", graph: String = active(c), style: ReaderStyle = c.readerStyle(), options: OrtSession.RunOptions? = null, progress: ((String) -> Unit)? = null) =
        renderCore(c, text, output, session, language, graph, style, options, progress)

    private suspend fun renderCore(c: Context, text: String, output: File, session: Session,
        language: String, graph: String, style: ReaderStyle, options: OrtSession.RunOptions?,
        progress: ((String) -> Unit)?, audio: FloatArray? = null, sourceStart: Long? = null,
        binding: PiperSource? = null) = withContext(Dispatchers.Default) {
        progress?.invoke("Oczekiwanie na dostęp do lektora")
        lock.withLock {
            val started = android.os.SystemClock.elapsedRealtime()
            check(installed(c, graph)) { "Najpierw pobierz modele Chatterbox" }
            check(sample(c, style.slot).isFile) { "Wybierz próbkę głosu" }
            val memory = android.app.ActivityManager.MemoryInfo()
            val manager = c.getSystemService(android.app.ActivityManager::class.java)
            if (audio != null) {
                check(binding == PiperSource.read(c, style.slot)) { "Zmieniono profil podczas odczytu" }
                session.cool()
            }
            val minimum = readerRamMinimum(if (audio == null) graph else "language_model_q4")
            for (attempt in 0..8) {
                manager.getMemoryInfo(memory)
                if (!memory.lowMemory && memory.availMem > minimum) break
                session.cool()
                val detail = "RAM • dostępne ${memory.availMem / 1000000} MB • wymagane ponad ${minimum / 1000000} MB" +
                    if (memory.lowMemory) " • Android zgłasza niedobór pamięci" else ""
                if (attempt == 8) error(detail + if (graph == "language_model") " • wybierz Q4" else " • zamknij inne aplikacje i spróbuj ponownie")
                progress?.invoke("$detail • czekam ${8 - attempt} s")
                delay(1000)
            }

            val trace = mutableListOf<String>()
            val selected = if (style.backend == "AUTO" && memory.availMem < minimum + 1000000000L) style.copy(backend = "CPU")
            else if (style.backend in QnnHtp.backends || style.backend in listOf("PAD", "NNAPI", "AUTO")) {
                val state = PadSnapshot.read(c)
                val allow = !state.low && PadAcceleration.allowVoice(state.available, state.threshold,
                    minimum, state.thermal ?: -1)
                style.copy(backend = if (allow) style.backend else "CPU",
                    threads = if ((state.thermal ?: 0) >= 3) minOf(2, style.threads) else style.threads)
            } else style
            fun now() = android.os.SystemClock.elapsedRealtime()
            fun memoryCheckpoint(stage: String) {
                manager.getMemoryInfo(memory)
                val nativeMb = android.os.Debug.getNativeHeapAllocatedSize() / 1000000L
                val pssMb = android.os.Debug.getPss() / 1000L
                trace.add("$stage: RAM wolny ${memory.availMem / 1000000L} MB, native heap $nativeMb MB, PSS $pssMb MB")
                check(!memory.lowMemory && memory.availMem > memory.threshold) {
                    "$stage: Android zgłasza niedobór RAM; zamknij inne aplikacje i ponów syntezę"
                }
            }
            memoryCheckpoint("start")
            val profileStart = now()
            progress?.invoke("Wczytywanie profilu głosu")
            val ref = speakerProfile(c, session, style, selected, trace, options, progress)
            if (trace.isEmpty()) trace.add("wejście: profil z pamięci")
            run {
                val prompt = ref.tensor(1).longBuffer
                val prefix = LongArray(prompt.remaining()).also { prompt.get(it) }
                val generationStart = now()
                trace.add("profil ${generationStart - profileStart} ms")
                if (audio != null) {
                    val worker = currentCoroutineContext()
                    memoryCheckpoint("przed analizą Piper")
                    // Keep the real target tensors. Only discrete content tokens come from Piper.
                    val parts = voiceStage(c, "speech_encoder", selected, trace, false, false) { encoder ->
                        piperWindows(audio).map { range ->
                            worker.ensureActive()
                            val size = range.last - range.first + 1
                            val clip = FloatArray(maxOf(size, 72000))
                            audio.copyInto(clip, 0, range.first, range.last + 1)
                            floats(clip, 1L, clip.size.toLong()).use { input ->
                                encoder.run(mapOf("audio_values" to input)).use { result ->
                                    val buf = result.tensor(1).longBuffer
                                    LongArray(piperTokenCount(size, clip.size, buf.remaining())).also { buf.get(it) }
                                }
                            }
                        }
                    }
                    worker.ensureActive()
                    memoryCheckpoint("przed konwersją barwy")
                    val wave = voiceStage(c, "conditional_decoder", selected, trace, false, false) { decoder ->
                        val chunks = parts.map { tokens ->
                            worker.ensureActive()
                            longs(prefix + tokens).use { speech ->
                                decoder.run(mapOf("speech_tokens" to speech, "speaker_embeddings" to ref.tensor(2),
                                    "speaker_features" to ref.tensor(3))).use { it.tensor(0).samples() }
                            }
                        }
                        val pcm = FloatArray(chunks.sumOf { it.size })
                        var offset = 0
                        for (chunk in chunks) {
                            chunk.copyInto(pcm, offset)
                            offset += chunk.size
                        }
                        pcm
                    }
                    worker.ensureActive()
                    check(wave.hasReaderSignal()) { "Konwersja barwy zwróciła ciszę" }
                    writeVoiceWave(wave, output)
                    diagnostic.value = "Piper → Chatterbox • profil ${style.slot + 1} • " +
                        trace.joinToString(", ") + " • " + synthesisReport(now() - (sourceStart ?: started), wave.size)
                    return@withLock
                }
                val tokenizer = session.tokenizer ?: JSONObject(asset(c, "tokenizer.json").readText()).also { session.tokenizer = it }
                val ids = tokenize(tokenizer, text, language)
                memoryCheckpoint("przed generacją")
                val generationRetryKey = "XNNPACK-generation-$graph"
                val generationCoolingDown = android.os.SystemClock.elapsedRealtime() <
                    (retryAt[generationRetryKey] ?: 0L)
                val availableProviders = OrtEnvironment.getAvailableProviders()
                trace.add("ONNX dostępne backendy: " + availableProviders.joinToString { it.name })
                if (generationCoolingDown) trace.add("generacja: okres ochronny XNNPACK")
                val generationBackend = readerGenerationBackend(selected.backend, generationCoolingDown,
                    availableProviders.any { it.name == "XNNPACK" })
                trace.add("generacja: model $graph, wybrano $generationBackend")
                val generated = if (generationBackend == "XNNPACK") {
                    try {
                        generate(c, session, ref, ids, graph, selected.copy(backend = "XNNPACK"), options, progress, trace).also {
                            trace.add("generacja: żądanie XNNPACK (możliwy fallback operatorów CPU)")
                        }
                    } catch (e: ai.onnxruntime.OrtException) {
                        ensureActive()
                        if (!QnnHtp.retryable(e)) throw e
                        retryAt[generationRetryKey] = android.os.SystemClock.elapsedRealtime() + 120000L
                        memoryCheckpoint("przed ponowieniem CPU")
                        trace.add("generacja: XNNPACK niedostępny, ponowienie CPU")
                        trace.add("generacja: przyczyna fallback ${e.javaClass.simpleName}")
                        generate(c, session, ref, ids, graph, selected.copy(backend = "CPU"), options, progress, trace)
                    }
                } else {
                    trace.add("generacja: CPU")
                    generate(c, session, ref, ids, graph, selected.copy(backend = "CPU"), options, progress, trace)
                }
                ensureActive()
                val decoderStart = now()
                trace.add("generacja ${decoderStart - generationStart} ms")
                trace.add("generacja: ${generated.size} tokenów, " +
                    String.format(java.util.Locale.ROOT, "%.2f tokenów/s", generated.size * 1000.0 / (decoderStart - generationStart).coerceAtLeast(1L)))
                manager.getMemoryInfo(memory)
                if (memory.lowMemory || memory.availMem - memory.threshold < minimum + 600000000L) {
                    session.cool()
                }
                memoryCheckpoint("przed dekoderem")
                progress?.invoke("Dekodowanie dźwięku • ${generated.size} tokenów")
                val wave = voiceStage(c, "conditional_decoder", selected, trace, progress != null, session.allowBenchmark) { decoder ->
                    longs(prefix + generated).use { speech ->
                        decoder.run(mapOf("speech_tokens" to speech, "speaker_embeddings" to ref.tensor(2),
                            "speaker_features" to ref.tensor(3)), options).use { it.tensor(0).samples() }
                    }
                }
                trace.add("dekoder ${now() - decoderStart} ms")
                check(wave.hasReaderSignal()) { "Dekoder Chatterbox zwrócił ciszę lub błędny sygnał" }
                writeVoiceWave(wave, output)
                diagnostic.value = models.getValue(graph).substringBefore(" •") + " • " + language +
                    " • " + trace.joinToString(", ") + " • " + synthesisReport(android.os.SystemClock.elapsedRealtime() - started, wave.size)
            }
        }
    }
}
