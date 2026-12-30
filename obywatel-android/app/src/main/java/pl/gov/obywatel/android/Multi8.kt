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

internal class Multi8 private constructor(private val folder: File, sid: Int = 0, weights: DoubleArray? = null, threads: Int = 7, private val backend: String = "CPU", cache: File = folder, private val fixedLength: Int? = null) : AutoCloseable {
    private val env by lazy { OrtEnvironment.getEnvironment() }
    private val fullGraph = backend=="DEC_VULKAN" && File(folder,Multi8Native.FRONT).isFile
    private val mixture = weights?.copyOf()
    private val alphabet: Map<String, Long>
    private val model: OrtSession?

    private val split = backend.startsWith("DEC_")
    private val workerCount = threads.coerceIn(1,7)
    private val native = if (backend == "DEC_VULKAN") Multi8Native(File(folder,Multi8Native.NAME)) else null
    private var decoderPath: File? = null
    private var decoder: OrtSession? = null
    private val decoderCache = linkedMapOf<Long, Pair<OrtSession, String>>()
    private var table: OnnxTensor? = null
    private val probe = if (backend == "CPU") null else File(cache, "multi8-profile-" + UUID.randomUUID())
    private var verified = backend == "CPU"
    var providerReport = "CPU"
        private set

    init {
        val json = JSONObject(File(folder, "voice.onnx.json").readText())
        require(json.getInt("num_speakers") == 8 && json.getJSONObject("audio").getInt("sample_rate") == 22050 &&
            json.getJSONObject("espeak").getString("voice") == "pl")
        alphabet = readAlphabet(json)
        val file = File(folder, "voice.onnx")
        model = if(fullGraph) null else try {
            OrtSession.SessionOptions().use { options ->
                if (weights != null) {
                    val (name, rows) = Multi8Table.read(file)
                    val data = java.nio.ByteBuffer.allocateDirect(rows.size * 4)
                        .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()
                    data.put(native?.withSpeaker(rows,sid,weights) ?: multi8Mix(rows, sid, weights))
                    data.rewind()
                    val tensor = OnnxTensor.createTensor(env, data, longArrayOf(8L, rows.size / 8L))
                    table = tensor
                    options.addInitializer(name, tensor)
                }
                if (split) {
                    val pair = Multi8Split.files(file,cache)
                    decoderPath = pair.second
                    options.setIntraOpNumThreads(workerCount)
                    options.setMemoryPatternOptimization(false)
                    return@use env.createSession(pair.first.path,options)
                }
                if (backend !in listOf("CPU", "XNNPACK")) {
                    options.setSymbolicDimensionValue("batch_size", 1L)
                    fixedLength?.let { options.setSymbolicDimensionValue("phonemes", it.toLong()) }
                }
                options.setIntraOpNumThreads(threads.coerceIn(1, 7))
                options.setMemoryPatternOptimization(false)
                val hybrid = backend.endsWith("_XNN")
                val device = multi8Device(backend)
                if (hybrid) {
                    options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
                    options.setIntraOpNumThreads(1)
                    options.addConfigEntry("session.intra_op.allow_spinning", "0")
                }
                when (device) {
                    "XNNPACK" -> {
                        options.setIntraOpNumThreads(1)
                        options.addConfigEntry("session.intra_op.allow_spinning", "0")
                        options.addXnnpack(mapOf("intra_op_num_threads" to threads.coerceIn(1, 7).toString()))
                    }
                    "NNAPI_FP16" -> options.addNnapi(java.util.EnumSet.of(ai.onnxruntime.providers.NNAPIFlags.CPU_DISABLED, ai.onnxruntime.providers.NNAPIFlags.USE_FP16))
                    "NNAPI", "PAD" -> options.addNnapi(java.util.EnumSet.of(ai.onnxruntime.providers.NNAPIFlags.CPU_DISABLED))
                    in QnnHtp.backends -> QnnHtp.register(options, device)
                }
                if (hybrid) options.addXnnpack(mapOf("intra_op_num_threads" to threads.coerceIn(1,7).toString()))
                probe?.let { check(it.mkdir()); options.enableProfiling(File(it, "run").path) }
                env.createSession(file.path, options).also { session ->
                    if (fixedLength != null) try {
                        val shape = (session.inputInfo.getValue("input").info as TensorInfo).shape
                        check(shape.contentEquals(longArrayOf(1L, fixedLength.toLong()))) {
                            "Nie udało się ustalić rozmiaru wejścia Multi8"
                        }
                    } catch (e: Throwable) {
                        session.close()
                        throw e
                    }
                }
            }
        } catch (e: Throwable) {
            table?.close()
            probe?.deleteRecursively()
            throw e
        }
    }

    fun speak(text: String, sid: Int): FloatArray = piperResample(speakNative(text, sid, ReaderStyle()), RATE)

    fun speakNative(text: String, sid: Int, style: ReaderStyle, options: OrtSession.RunOptions? = null): FloatArray {
        require(sid in 0..7)
        if(fullGraph) {
            val pcm=checkNotNull(native).speak(Multi8Polish.ids(text,alphabet),sid,multi8Scales(style),mixture)
            check(pcm.all { it.isFinite() } && pcm.hasReaderSignal())
            providerReport="Multi8 GGUF • enkoder i dekoder GGML Vulkan"
            return pcm
        }
        return OnnxTensor.createTensor(env, LongBuffer.wrap(longArrayOf(sid.toLong())), longArrayOf(1)).use { speaker ->
            synthesize(text, speaker, style, options).also { if (!split) verifyProvider(checkNotNull(model)) }
        }
    }

    private fun synthesize(text: String, speaker: OnnxTensor, style: ReaderStyle, options: OrtSession.RunOptions?): FloatArray {
        val ids = Multi8Polish.ids(text, alphabet)
        check(fixedLength == null || fixedLength == ids.size)
        val n = ids.size.toLong()
        return OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1,n)).use { input ->
            OnnxTensor.createTensor(env, LongBuffer.wrap(longArrayOf(n)), longArrayOf(1)).use { length ->
                OnnxTensor.createTensor(env, FloatBuffer.wrap(multi8Scales(style)), longArrayOf(3)).use { scales ->
                    checkNotNull(model).run(mapOf("input" to input, "input_lengths" to length, "scales" to scales, "sid" to speaker), options).use {
                        if (split) return decode(it[0] as OnnxTensor,it[1] as OnnxTensor,options)
                        val buffer = (it[0] as OnnxTensor).floatBuffer
                        require(buffer.remaining() in 2..22050 * 90)
                        val wave = FloatArray(buffer.remaining())
                        buffer.get(wave)
                        wave.also { check(it.hasReaderSignal()) { "Piper zwrócił ciszę" } }
                    }
                }
            }
        }
    }
    internal suspend fun cancellableSpeech(text: String, sid: Int, style: ReaderStyle): FloatArray =
        suspendCancellableCoroutine { continuation ->
            if(fullGraph) {
                if(continuation.isActive) continuation.resumeWith(runCatching { speakNative(text,sid,style) })
                return@suspendCancellableCoroutine
            }
            val options = OrtSession.RunOptions()
            var closed = false
            continuation.invokeOnCancellation {
                synchronized(options) { if (!closed) runCatching { options.setTerminate(true) } }
            }
            try {
                if (continuation.isActive) continuation.resumeWith(runCatching { speakNative(text,sid,style,options) })
            } finally {
                synchronized(options) { closed = true; options.close() }
            }
        }

    private val contextId by lazy {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        digest.update("v1/${BuildConfig.VERSION_CODE}/${android.os.Build.FINGERPRINT}/$backend/".toByteArray())
        checkNotNull(decoderPath).inputStream().use { input ->
            val block = ByteArray(65536)
            while (true) {
                val count = input.read(block)
                if (count < 0) break
                digest.update(block, 0, count)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun publishContext(temp: File, target: File) {
        val limit = 256L * 1024 * 1024
        if (temp.length() !in 1L..limit || !temp.renameTo(target)) return
        val entries = target.parentFile?.listFiles() ?: return
        var total = 0L
        for (file in entries.sortedByDescending { it.lastModified() }) {
            if (file.name.startsWith("pending-")) {
                if (file.lastModified() < System.currentTimeMillis() - 86400000L) file.delete()
                continue
            }
            total += file.length()
            if (total > limit) file.delete()
        }
    }

    private fun decode(z: OnnxTensor, voice: OnnxTensor, run: OrtSession.RunOptions?): FloatArray {
        val frames = z.info.shape.last()
        val samples = multi8Samples(frames)
        require(z.info.shape.contentEquals(longArrayOf(1,192,frames)))
        require(voice.info.shape.contentEquals(longArrayOf(1,512,1)))
        if (native != null) {
            require(frames <= 1024) { "Zbyt długi fragment GGUF" }
            val pcm = native.render(FloatArray(192*frames.toInt()).also { z.floatBuffer.get(it) },
                FloatArray(512).also { voice.floatBuffer.get(it) })
            check(pcm.size.toLong()==samples && pcm.all { it.isFinite() } && pcm.hasReaderSignal())
            providerReport = "GGML Vulkan • Multi8 GGUF"
            return pcm
        }
        var usedQdq = false
        var fallbackToBase = false
        var pending: File? = null
        var target: File? = null
        val cached = decoderCache.remove(frames)
        if (cached != null) {
            decoderCache[frames] = cached
            decoder = cached.first
            providerReport = cached.second
            verified = true
        } else {
            decoder = null
            verified = false
            // Bound native memory: at most two decoder sessions, including the new one.
            if (decoderCache.size >= 2) {
                val oldest = decoderCache.entries.first()
                decoderCache.remove(oldest.key)
                oldest.value.first.close()
            }
            val dir = checkNotNull(probe)
            fun openDecoder(source: File, export: File? = null): OrtSession = OrtSession.SessionOptions().use { config ->
                check(dir.mkdirs() || dir.isDirectory)
                if (export != null) {
                    config.addConfigEntry("ep.context_enable", "1")
                    config.addConfigEntry("ep.context_embed_mode", "1")
                    config.addConfigEntry("ep.context_file_path", export.absolutePath)
                }
                config.setIntraOpNumThreads(workerCount)
                config.setSymbolicDimensionValue("frames",frames)
                config.setSymbolicDimensionValue("samples",samples)
                config.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
                when (backend) {
                    "DEC_NNAPI" -> config.addNnapi(java.util.EnumSet.of(ai.onnxruntime.providers.NNAPIFlags.CPU_DISABLED))
                    "DEC_GPU","DEC_DSP","DEC_QNN" -> QnnHtp.register(config,backend.removePrefix("DEC_"))
                    else -> error("Nieznany dekoder")
                }
                config.enableProfiling(File(dir,"decoder").path)
                env.createSession(source.path,config).also { session ->
                    try {
                        val latent = (session.inputInfo.getValue("/Mul_7_output_0").info as TensorInfo).shape
                        val conditioning = (session.inputInfo.getValue("/Unsqueeze_output_0").info as TensorInfo).shape
                        check(latent.contentEquals(longArrayOf(1,192,frames)) &&
                            conditioning.contentEquals(longArrayOf(1,512,1))) {
                            "Dekoder Multi8 nie ma wymaganych statycznych wymiarów wejścia"
                        }
                    } catch (e: Throwable) {
                        runCatching { session.close() }.exceptionOrNull()?.let { cleanup ->
                            if (cleanup !== e) e.addSuppressed(cleanup)
                        }
                        dir.deleteRecursively()
                        throw e
                    }
                }
            }

            val base = checkNotNull(decoderPath)
            val variant = File(folder, "qdq/decoder-$frames.onnx")
            val variantId = if (backend in listOf("DEC_QNN","DEC_DSP") && variant.isFile) {
                try {
                    multi8VerifiedVariant(variant)
                } catch (e: Exception) {
                    android.util.Log.w("Multi8","Odrzucono QDQ $backend frames=$frames",e)
                    null
                }
            } else null
            val original = if (variantId != null) variant else base
            val disk = if (backend in listOf("DEC_GPU","DEC_DSP","DEC_QNN")) try {
                val root = File(dir.parentFile, "multi8-qnn")
                check(root.mkdirs() || root.isDirectory)
                val key = variantId?.let { "$contextId-$it" } ?: contextId
                File(root, "$key-$frames-$samples.onnx")
            } catch (_: Exception) { null } else null
            target = disk
            if (disk != null && disk.isFile) {
                try {
                    decoder = openDecoder(disk)
                    runCatching { disk.setLastModified(System.currentTimeMillis()) }
                } catch (_: Exception) {
                    runCatching { disk.delete() }
                }
            }
            if (decoder == null && disk != null) {
                val temp = File(disk.parentFile, "pending-${UUID.randomUUID()}.onnx")
                try {
                    decoder = openDecoder(original, temp)
                    pending = temp
                } catch (_: Exception) {
                    // Context export is optional on older QNN drivers.
                    runCatching { temp.delete() }
                }
            }
            if (decoder == null) {
                decoder = try { openDecoder(original) } catch (e: Exception) {
                    if (variantId == null || e is CancellationException) throw e
                    android.util.Log.w("Multi8","Błąd otwarcia QDQ $backend frames=$frames",e)
                    target = null
                    fallbackToBase = true
                    openDecoder(base)
                }
            }
            usedQdq = variantId != null && !fallbackToBase
        }
        val active = checkNotNull(decoder)
        val inputs = mapOf("/Mul_7_output_0" to z,"/Unsqueeze_output_0" to voice)
        try {
        val pcm = active.run(inputs,run).use { result ->
            val buffer = (result[0] as OnnxTensor).floatBuffer
            check(buffer.remaining().toLong() == samples)
            FloatArray(samples.toInt()).also { buffer.get(it) }
        }
        check(pcm.all { it.isFinite() } && pcm.hasReaderSignal())
            verifyProvider(active)
            if (usedQdq) providerReport += " • QDQ uint8"
            pending?.let { temp -> runCatching { publishContext(temp, checkNotNull(target)) } }
            decoderCache[frames] = active to providerReport
            return pcm
        } catch (failure: Throwable) {
            if (pending == null) runCatching { target?.delete() }
            // Never reuse a decoder after failed or cancelled native inference.
            decoderCache.remove(frames)
            verified = false
            decoder = null
            // Preserve the inference error even if native session cleanup fails.
            runCatching { active.close() }.exceptionOrNull()?.let { cleanup ->
                if (cleanup !== failure) failure.addSuppressed(cleanup)
            }
            probe?.deleteRecursively()
            throw failure
        } finally {
            runCatching { pending?.delete() }
        }
    }

    private fun verifyProvider(active: OrtSession) {
        if (verified) return
        val directory = checkNotNull(probe)
        try {
            val file = File(active.endProfiling())
            check(file.canonicalFile.parentFile == directory.canonicalFile && file.isFile)
            val providers = mutableMapOf<String, Int>()
            file.reader().use { source ->
                android.util.JsonReader(source).use { json ->
                    json.beginArray()
                    while (json.hasNext()) {
                        var category = ""
                        var provider = ""
                        json.beginObject()
                        while (json.hasNext()) when (json.nextName()) {
                            "cat" -> category = json.nextString()
                            "args" -> {
                                json.beginObject()
                                while (json.hasNext()) {
                                    if (json.nextName() == "provider") provider = json.nextString() else json.skipValue()
                                }
                                json.endObject()
                            }
                            else -> json.skipValue()
                        }
                        json.endObject()
                        if (category == "Node" && provider.isNotBlank())
                            providers[provider] = 1 + (providers[provider] ?: 0)
                    }
                    json.endArray()
                }
            }
            val key = when (multi8Device(backend)) {
                "XNNPACK" -> "xnnpack"
                "DEC_NNAPI", "NNAPI", "NNAPI_FP16", "PAD" -> "nnapi"
                else -> "qnn"
            }
            check(providers.keys.any { it.contains(key, ignoreCase = true) }) { "Brak operatorów $backend w profilu" }
            providerReport = "$backend • " + providers.entries.joinToString { "${it.key}: ${it.value}" }
            verified = true
        } finally { directory.deleteRecursively() }
    }

    override fun close() {
        try {
            try {
                native?.close()
                val sessions = (decoderCache.values.map { it.first } + listOfNotNull(decoder)).distinct()
                decoderCache.clear()
                decoder = null
                sessions.forEach { runCatching { it.close() } }
            } finally { model?.close() }
        }
        finally { try { table?.close() } finally { probe?.deleteRecursively() } }
    }

    companion object {
        const val RATE = 22050
        const val ENGINE = "internal:multi8-pl-high"
        const val PHRASE = "Dzień dobry. Dzisiaj rano poszliśmy na spacer, a potem wróciliśmy do domu."
        private const val URL = "https://huggingface.co/fox3000foxy/piper-voices-collection/resolve/" +
            "81171151d112ec74568eaa21f4dcefa4cd69aad2/drewThomasson--Pipertts/content_piper_src_python_multi8plen147.onnx.onnx"
        fun activate(c: Context, slot: Int, sid: Int, weights: DoubleArray? = null) {
            require(slot in 0..7 && sid in 0..7 && installed(c))
            require(weights == null || LocalPolishVoice.hasVoice(c, slot))
            PiperLibrary.select(c, slot, null)
            PiperSource.save(c, slot, PiperSource(ENGINE, sid.toString() + (weights?.joinToString(",", "|") ?: "")))
        }

        private val gate = Mutex()
        suspend fun openCpuWorker(c: Context, threads: Int): Multi8 = gate.withLock {
            check(installed(c))
            Multi8(dir(c), threads=threads)
        }
        private fun dir(c: Context) = File(c.noBackupFilesDir, "multi8-pl-v1")
        fun installed(c: Context) = Multi8Native.ready(dir(c)) || onnxInstalled(c)
        fun onnxInstalled(c: Context) = File(dir(c), "voice.onnx").length() == 128276666L &&
            File(dir(c), "voice.onnx.json").length() == 6988L

        suspend fun install(c: Context, progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
            gate.withLock {
                if (installed(c)) return@withLock
                val stage = File(c.noBackupFilesDir, "multi8-stage")
                check(stage.deleteRecursively() && stage.mkdir())
                try {
                    val client = okhttp3.OkHttpClient.Builder().followSslRedirects(false)
                        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS).build()
                    for ((suffix, size) in listOf(".json" to 6988L, "" to 128276666L)) {
                        val target = File(stage, "voice.onnx$suffix")
                        val request = okhttp3.Request.Builder().url(URL + suffix).build()
                        client.newCall(request).execute().use { response ->
                            check(response.isSuccessful) { "Multi8 • HTTP ${response.code}" }
                            val input = checkNotNull(response.body).byteStream()
                            val buffer = ByteArray(65536)
                            target.outputStream().use { output ->
                                var total = 0L
                                var percent = -1
                                while (true) {
                                    ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    total += n
                                    check(total <= size)
                                    output.write(buffer, 0, n)
                                    val p = (100 * total / size).toInt()
                                    if (suffix.isEmpty() && p != percent) { progress(p); percent = p }
                                }
                                check(total == size) { "Niepełny plik Multi8" }
                            }
                        }
                    }
                    ensureActive()
                    Multi8(stage).use { it.speak("Dzień dobry.", 0) }
                    ensureActive()
                    check(dir(c).deleteRecursively() && stage.renameTo(dir(c))) { "Nie udało się zapisać Multi8" }
                } finally { stage.deleteRecursively() }
            }
        }

        fun validBinding(voice: String): Boolean = runCatching {
            val source = PiperSource(ENGINE, voice)
            val sid = source.speaker.toInt()
            require(sid in 0..7 && voice.length <= 256)
            multi8Strength(sid, source.blend, 1f)
            true
        }.getOrDefault(false)

        fun selected(c: Context, slot: Int): PiperSource =
            PiperSource.read(c, slot)?.takeIf { it.engine == ENGINE && validBinding(it.voice) }
                ?: PiperSource(ENGINE, "0")

        private fun readAlphabet(json: JSONObject): Map<String, Long> {
            val ids = json.getJSONObject("phoneme_id_map")
            return ids.keys().asSequence().associateWith { key ->
                ids.getJSONArray(key).getLong(0).also { require(it in 0L..255L) }
            }
        }

        private val cooling = mutableMapOf<String, Long>()
        private fun pref(c: Context) = c.getSharedPreferences("reader_voice", 0)
        fun backends(): List<String> {
            val available = OrtEnvironment.getAvailableProviders().map { it.name }
            return listOf("CPU") +
                (if ("XNNPACK" in available) listOf("XNNPACK") else emptyList()) +
                (if ("NNAPI" in available) listOf("NNAPI","NNAPI_FP16","NNAPI_FIXED") else emptyList()) +
                (if (QnnHtp.available()) listOf("GPU_FIXED","DEC_GPU","DEC_DSP","DEC_QNN") else emptyList())
        }

        suspend fun render(c: Context, session: WarmGraph<Multi8>, text: String, style: ReaderStyle, bindings: MutableMap<Int,PiperSource>? = null, benchmark: Boolean = false): Pair<FloatArray, String> =
            withContext(Dispatchers.Default) {
                gate.withLock {
                    check(installed(c)) { "Pobierz Multi8 High" }
                    val chosen = style.stockSid?.let { PiperSource(ENGINE,it.toString()) }
                        ?: bindings?.getOrPut(style.slot) { selected(c, style.slot) } ?: selected(c, style.slot)
                    val sid = chosen.speaker.toInt()
                    val standalone = !onnxInstalled(c) && Multi8Native.ready(dir(c))
                    val stock = style.stockSid != null && !benchmark && style.backend == "PIPER_AUTO"
                    val settings = c.getSharedPreferences(STOCK,0)
                    val blend = if (stock) {
                        fun snapshot(): PiperSource {
                            val mix = multi8Profile(settings.getString("mix-$sid",null))
                            return PiperSource(ENGINE,sid.toString() + (mix?.joinToString(",", "|") ?: ""))
                        }
                        (bindings?.getOrPut(-1-sid) { snapshot() } ?: snapshot()).blend
                    } else multi8Strength(sid, chosen.blend, style.piperBlend)
                    val useNative = standalone || (stock && settings.getBoolean("nativeGGUF",false))
                    val available = if(useNative) listOf("DEC_VULKAN") else extendedMulti8Engines(backends())
                    val requested = if (useNative) "DEC_VULKAN" else when (style.backend) {
                        "PIPER_AUTO" -> pref(c).getString(stockKey(),null)?.takeIf {
                            it in available
                        } ?: "CPU"
                        "AUTO" -> pref(c).getString("multi8Auto-v3-${BuildConfig.VERSION_CODE}", null)
                            ?.takeIf { it in available } ?: listOf("NNAPI","XNNPACK").firstOrNull { it in available && (cooling[it] ?: 0L) <= android.os.SystemClock.elapsedRealtime() } ?: "CPU"
                        "PAD" -> "NNAPI"
                        else -> style.backend
                    }
                    val now = android.os.SystemClock.elapsedRealtime()
                    val memory = android.app.ActivityManager.MemoryInfo()
                    c.getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(memory)
                    val testing = benchmark || (style.stockSid != null && style.backend != "PIPER_AUTO")
                    val selectedBackend = if (requested in available && (testing || (cooling[requested] ?: 0L) <= now) &&
                        (requested in listOf("CPU", "XNNPACK") || (!memory.lowMemory && memory.availMem > memory.threshold + 350000000L)))
                        requested else "CPU"
                    if ((testing || standalone) && selectedBackend != requested)
                        error("Za mało wolnej pamięci lub brak sterownika")
                    suspend fun speak(mode: String): Pair<FloatArray, String> {
                        val workers = if (style.backend=="PIPER_AUTO" && mode==requested)
                            pref(c).getInt(stockKey()+"-workers",style.threads).coerceIn(1,7)
                            else if (style.backend=="AUTO" && mode==requested)
                            pref(c).getInt("multi8Workers-${BuildConfig.VERSION_CODE}",style.threads).coerceIn(1,7)
                            else style.threads
                        // Use exact lengths only. Padding would alter the VITS sequence mask.
                        val length = multi8FixedLength(mode) {
                            val json = JSONObject(File(dir(c), "voice.onnx.json").readText())
                            Multi8Polish.ids(text, readAlphabet(json)).size
                        }
                        val signature = "$sid/${blend?.joinToString(",")}/$workers/$mode/$length"
                        return session.run(signature, { Multi8(dir(c), sid, blend, workers, mode, c.cacheDir, length) }) {
                            ensureActive()
                            val pcm = it.cancellableSpeech(text, sid, style)
                            ensureActive()
                            pcm to it.providerReport
                        }
                    }
                    try {
                        val result = speak(selectedBackend)
                        if (selectedBackend != requested) result.first to "${result.second} • $requested niedostępny" else result
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) {
                        if (standalone || testing || selectedBackend == "CPU") throw e
                        ensureActive()
                        if (selectedBackend == "DEC_VULKAN") {
                            android.util.Log.w("Multi8","Błąd GGUF, powrót do ONNX",e)
                            settings.edit().putBoolean("nativeGGUF",false).apply()
                        } else if (style.backend == "PIPER_AUTO") pref(c).edit().putString(stockKey(),"CPU").apply()
                        cooling[selectedBackend] = android.os.SystemClock.elapsedRealtime() + 120000L
                        session.close()
                        val result = speak("CPU")
                        result.first to "CPU • powrót z $selectedBackend (${e.javaClass.simpleName})"
                    } catch (e: LinkageError) {
                        if (standalone || testing || selectedBackend == "CPU") throw e
                        ensureActive()
                        if (selectedBackend == "DEC_VULKAN") {
                            android.util.Log.w("Multi8","Błąd GGUF, powrót do ONNX",e)
                            settings.edit().putBoolean("nativeGGUF",false).apply()
                        } else if (style.backend == "PIPER_AUTO") pref(c).edit().putString(stockKey(),"CPU").apply()
                        cooling[selectedBackend] = android.os.SystemClock.elapsedRealtime() + 120000L
                        session.close()
                        speak("CPU").first to "CPU • brak biblioteki $selectedBackend"
                    }
                }
            }

        private val tuning = Mutex()
        private fun stockKey() = "piperStock-v4-${BuildConfig.VERSION_CODE}-${android.os.Build.FINGERPRINT}"
        fun selectStockCpu(c: Context) { pref(c).edit().putString(stockKey(),"CPU").apply() }
        fun stockReport(c: Context) = pref(c).getString(stockKey()+"-report",null)
        fun stockEngine(c: Context) = pref(c).getString(stockKey(),null)
        suspend fun stockBenchmark(c: Context, style: ReaderStyle, extended: Boolean = false, progress: (String)->Unit) =
            tuning.withLock { measure(c,style,!extended,progress) }
        private fun profileKey() = "multi8Auto-v3-${BuildConfig.VERSION_CODE}"
        suspend fun calibrate(c: Context, style: ReaderStyle, progress: (String)->Unit) {
            if (!onnxInstalled(c) || style.backend!="AUTO" || pref(c).contains(profileKey())) return
            tuning.withLock {
                if (pref(c).contains(profileKey()) || !installed(c)) return@withLock
                val ram = android.app.ActivityManager.MemoryInfo()
                c.getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(ram)
                if (ram.lowMemory || ram.availMem <= ram.threshold + 550000000L) return@withLock
                measure(c,style,true,progress)
            }
        }

        suspend fun benchmark(c: Context, style: ReaderStyle, progress: (String) -> Unit): String =
            tuning.withLock { measure(c,style,false,progress) }

        private suspend fun measure(c: Context, style: ReaderStyle, quick: Boolean, progress: (String) -> Unit): String {
            val phrase = if (quick) "Dzień dobry, jak się masz?" else PHRASE
            val trials = if (quick && style.stockSid == null) 1 else 3
            val results = mutableListOf<Triple<String, Int, Double>>()
            val notes = mutableListOf<String>()
            val engines = if (style.stockSid != null && !quick) extendedMulti8Engines(backends())
                else if (style.stockSid != null) stockEngines(backends())
                else backends().filterNot { quick && it.endsWith("_FIXED") }
            if (!quick && style.stockSid != null)
                notes.add("DEC = stały dekoder i dynamiczna część na CPU. HTP wymaga osobnego modelu kwantowanego.")
            for (backend in engines) for (workers in (if (!quick && backend in listOf("CPU","XNNPACK")) listOf(2,3,4,5,6,7) else listOf(style.threads))) {
                currentCoroutineContext().ensureActive()
                // Graph compatibility may depend on voice, thread count and input shape.
                val skipKey = stockKey()+"-skip-v2-"+backend+"-"+workers+"-"+style.stockSid+"-"+phrase.hashCode()
                val skip = pref(c).getString(skipKey,null)
                if (quick && skip != null && backend != "CPU") {
                    notes.add("$backend • pominięto po wcześniejszym teście: $skip")
                    continue
                }
                progress("Pomiar $backend • inicjalizacja i synteza")
                try {
                    WarmGraph<Multi8>().use { warm ->
                        val t = android.os.SystemClock.elapsedRealtime()
                        val first = render(c, warm, phrase, style.copy(backend = backend, threads = workers), benchmark = true)
                        val cold = android.os.SystemClock.elapsedRealtime() - t
                        // A fallback is not a successful measurement for the requested accelerator.
                        if (backend != "CPU" && !first.second.startsWith("$backend •")) {
                            notes.add("$backend: ${first.second}")
                        } else {
                            val samples = mutableListOf<Double>()
                            for (attempt in 1..trials) {
                                currentCoroutineContext().ensureActive()
                                progress("Pomiar $backend • próba $attempt/$trials")
                                val start = android.os.SystemClock.elapsedRealtimeNanos()
                                // Changing input sizes includes the cost of recompiling a fixed graph.
                                val sample = if (quick) phrase else multi8TrialText(attempt)
                                val run = render(c, warm, sample, style.copy(backend = backend, threads = workers), benchmark = true)
                                val ns = android.os.SystemClock.elapsedRealtimeNanos() - start
                                if (backend != "CPU" && !run.second.startsWith("$backend •")) break
                                check(run.first.isNotEmpty())
                                samples.add(ns.toDouble() * RATE / (1e9 * run.first.size))
                            }
                            if (samples.size == trials) {
                                val median = samples.sorted()[trials/2]
                                results.add(Triple(backend,workers,median))
                                // A successful explicit retest supersedes an earlier graph failure.
                                pref(c).edit().remove(skipKey).apply()
                                notes.add("$backend ($workers): mediana RTF " +
                                    java.lang.String.format(java.util.Locale.ROOT, "%.2f", median) +
                                    ", start ${cold} ms • ${first.second}")
                            } else notes.add("$backend: powrót do CPU")
                        }
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    val reason = multi8Incompatibility(e.message.orEmpty())
                    if (reason != null && backend != "CPU") pref(c).edit().putString(skipKey,reason).apply()
                    notes.add("$backend • " + (reason ?: e.message.orEmpty().take(150).ifBlank { "Próba nieudana" }))
                }
                catch (_: LinkageError) { notes.add("$backend: brak biblioteki") }
            }
            currentCoroutineContext().ensureActive()
            val best = results.minByOrNull { it.third } ?: error("Żaden backend nie zadziałał")
            if (style.stockSid != null) {
                val cpu = results.filter { it.first == "CPU" }.minByOrNull { it.third }
                val winner = if (cpu != null && best.third >= cpu.third * .95) cpu else best
                pref(c).edit().putString(stockKey(),winner.first)
                    .putInt(stockKey()+"-workers",winner.second)
                    .putString(stockKey()+"-report",notes.joinToString("\n")).apply()
                return "Wybrano ${winner.first} (${winner.second} wątków) • " + results.joinToString { (name, threads, rtf) ->
                    "$name ($threads) " + java.lang.String.format(java.util.Locale.ROOT,"%.2f",rtf)
                }
            }
            pref(c).edit().putString("multi8LastReport",notes.joinToString(" | ")).putString("multi8Auto-v3-${BuildConfig.VERSION_CODE}", best.first)
                .putInt("multi8Workers-${BuildConfig.VERSION_CODE}",best.second).apply()
            return "AUTO: ${best.first} • wątki ${best.second} • " + notes.joinToString(" | ")
        }

        suspend fun preview(c: Context, text: String, sid: Int, style: ReaderStyle): Pair<FloatArray, String> {
            require(sid in 0..7)
            return WarmGraph<Multi8>().use { warm ->
                render(c, warm, text, style, mutableMapOf(style.slot to PiperSource(ENGINE, sid.toString())))
            }
        }

        suspend fun audioNative(c: Context, text: String, sid: Int, style: ReaderStyle) =
            preview(c, text, sid, style).first

        suspend fun audio(c: Context, text: String, sid: Int, weights: DoubleArray? = null) = withContext(Dispatchers.Default) {
            gate.withLock {
                check(installed(c)) { "Pobierz Multi8 High" }
                Multi8(dir(c), sid, weights).use { it.speak(text, sid) }
            }
        }

        suspend fun candidates(c: Context, progress: (String) -> Unit) = withContext(Dispatchers.Default) {
            gate.withLock {
                Multi8(dir(c)).use { model ->
                    List(8) { sid ->
                        ensureActive()
                        withContext(Dispatchers.Main) { progress("Przygotowanie głosu ${sid+1}/8") }
                        piperResample(model.cancellableSpeech(PHRASE, sid, ReaderStyle()), RATE)
                    }
                }
            }
        }
    }
}

internal fun multi8Scales(style: ReaderStyle) = floatArrayOf(
    (style.piperNoise * (1f + .3f * (style.emotion - .5f))).coerceIn(0f, 1.2f),
    1f / style.rate.coerceIn(0.5f, 2f),
    (style.piperRhythm * (1f + .6f * (style.emotion - .5f))).coerceIn(0f, 1.2f))

internal fun multi8Strength(sid: Int, weights: DoubleArray?, strength: Float): DoubleArray? {
    if (weights == null || strength <= 0f) return null
    require(sid in 0..7 && weights.size == 8 && weights.all { it in 0.0..1.0 } &&
        kotlin.math.abs(weights.sum() - 1.0) < .00001)
    val ratio = strength.coerceIn(0f, 1f).toDouble()
    return DoubleArray(8) { i -> ratio * weights[i] + if (i == sid) 1.0 - ratio else 0.0 }
}

internal fun multi8FixedLength(mode: String, count: () -> Int): Int? =
    if (mode.removeSuffix("_XNN").endsWith("_FIXED")) count().also { require(it > 0) } else null

internal fun multi8TrialText(attempt: Int) = when (attempt) {
    1 -> "Dzień dobry, jak się masz?"
    2 -> "Wczoraj po południu wybraliśmy się na krótki spacer."
    3 -> Multi8.PHRASE
    else -> error("Nieznany numer próby")
}

internal fun stockEngines(available: List<String>) =
    listOf("CPU","XNNPACK","NNAPI","NNAPI_FP16").filter { it in available }

internal fun multi8Device(mode: String) = mode.removeSuffix("_XNN").removeSuffix("_FIXED")

internal fun extendedMulti8Engines(available: List<String>): List<String> = buildList {
    addAll(available.filterNot { multi8Device(it) in listOf("DSP","QNN") || it == "GPU" })
    if ("NNAPI" in available) {
        add("NNAPI_FP16_FIXED")
        add("DEC_NNAPI")
        if ("XNNPACK" in available) {
            add("NNAPI_XNN")
            add("NNAPI_FP16_FIXED_XNN")
        }
    }
    if ("GPU_FIXED" in available || "GPU" in available) {
        add("GPU_FIXED")
        if ("XNNPACK" in available) add("GPU_FIXED_XNN")
    }
    if ("NNAPI" in available && "XNNPACK" in available) add("NNAPI_FIXED_XNN")
}.distinct()

internal fun multi8Incompatibility(message: String): String? {
    val lower = message.lowercase()
    return when {
        "brak operatorów" in lower -> "Profil nie potwierdził przyspieszenia."
        "finaliz" in lower && "graph" in lower -> "Sterownik nie przygotował grafu Multi8."
        else -> null
    }
}
