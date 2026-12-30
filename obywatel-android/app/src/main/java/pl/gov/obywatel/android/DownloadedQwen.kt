// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.app.ActivityManager
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.*
import kotlinx.coroutines.tasks.await
import pl.gov.obywatel.android.ai.assistant.domain.LlmMessage
import pl.gov.obywatel.android.ai.assistant.domain.LlmContentPart
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.*
import pl.gov.obywatel.android.ai.assistant.data.*
import pl.gov.obywatel.android.ai.assistant.domain.LlmModelId

internal fun selectablePack(key: String?): QwenPack? =
    qwenPacks.singleOrNull { it.key == key && (it.parts.size == 1 || it.onnx) }

internal fun activeQwen(context: Context): QwenPack? =
    ModelJson.load(context).let {
        selectablePack(context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE).getString("checked", null))
    }

internal fun downloadedModelFile(root: File, pack: QwenPack): File {
    require(selectablePack(pack.key) == pack)
    // Only the Android-owned root may be an alias. Reject links below it.
    val dir = File(root.canonicalFile, pack.key)
    val file = File(dir, pack.parts.first().name)
    require(dir.canonicalFile == dir && file.canonicalFile == file) { "Nieprawidłowa ścieżka pliku modelu." }
    return file
}

internal suspend fun verifyQwenFile(file: File, part: QwenPart) {
    require(file.isFile && file.canRead()) { "Brak dostępnego pliku modelu. Sprawdź pobieranie." }
    require(file.length() == part.size) { "Niepełny plik modelu. Pobrano ${file.length()} z ${part.size} bajtów." }
    require(file.canonicalFile == file.absoluteFile) { "Ścieżka modelu zmieniła się." }
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(262144)
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    require(digest.digest().joinToString("") { "%02x".format(it) } == part.hash) { "Błędna suma SHA-256. Pobierz model ponownie." }
}

internal class DownloadedQwen(private val context: Context, val pack: QwenPack, private val extractOnly: Boolean = false) {
    private val supportsThinking = !pack.onnx && (pack.isDistill38 ||
        pack.repo.substringAfter('/').startsWith("Qwen3-", ignoreCase = true))
    private val id = LlmModelId(pack.key)
    private val prefs = context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE)
    @Volatile private var processLabel = ""
    @Volatile var lastFailure: String? = null
        private set
    var activationMode = ""
        private set

    private suspend fun pagingPreset(): GgufPreset? {
        if (!prefs.getBoolean(PAGED_GGUF, false)) {
            if (prefs.contains(PAGED_GGUF) || !android.os.Process.is64Bit()) return null
            val snapshot = withContext(Dispatchers.IO) { PadSnapshot.read(context) }
            return if (pack.admission(snapshot, PadOptions.read(context)) == ModelAdmission.MAPPED_CPU)
                pack.preset("AUTO") else null
        }
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(info)
        if (!pack.canPage(info.totalMem, android.os.Process.is64Bit())) return null
        return pack.preset(prefs.getString(GGUF_PRESET, "AUTO"))
    }

    private fun onnxMode(): String {
        val p = context.getSharedPreferences("pad_llm", 0)
        return p.getString("onnxMode", if (p.getBoolean("qnnOnnx", false)) "QNN" else "CPU") ?: "CPU"
    }

    private fun provider(tokens: Int, threads: Int, testing: Boolean, report: (String) -> Unit = {},
        safe: Boolean = !testing && prefs.getString("safe_pack", null) == pack.key,
        layers: Int = 0, engineReport: (String) -> Unit = report, longReply: Boolean = false, preset: GgufPreset?,
        backend: String = "CPU", benchmark: Boolean = false, retryableLoad: () -> Unit = {}): LlamaCppProvider {
        val paged = preset != null
        val attempt = paged && prefs.getBoolean(GGUF_TRY, false)
        require(selectablePack(pack.key) == pack)
        val options = PadOptions.read(context)
        val part = pack.parts.first()
        return LlamaCppProvider(models = LlamaModelSource { requested ->
            require(requested == id)
            val file = try { downloadedModelFile(context.noBackupFilesDir, pack) } catch (e: Exception) {
                report("Nie można bezpiecznie otworzyć ścieżki modelu.")
                throw e
            }
            val modified = file.lastModified()
            try {
                verifyQwenFile(file, part)
                if (pack.onnx) {
                    val vocabulary = pack.parts.last()
                    verifyQwenFile(File(file.parentFile, vocabulary.name), vocabulary)
                }
            } catch (e: IllegalArgumentException) {
                report(e.message ?: "Nie można zweryfikować modelu.")
                throw e
            } catch (e: java.io.IOException) {
                report("Błąd odczytu pliku modelu.")
                throw e
            }
            val memory = ActivityManager.MemoryInfo()
            requireNotNull(context.getSystemService(ActivityManager::class.java)).getMemoryInfo(memory)
            val needed = pack.admissionBytes(paged, attempt) + memory.threshold
            if (paged && !prefs.contains(PAGED_GGUF) &&
                pack.admission(PadSnapshot.read(context), options) == ModelAdmission.BLOCKED) {
                report("Zmieniła się dostępność pamięci. Odśwież RAM i ponów próbę.")
                throw IllegalStateException("Memory pressure")
            }
            if (memory.lowMemory || memory.availMem <= needed) {
                report("Za mało wolnego RAM. Dostępne ${memory.availMem / 1000000} MB, wymagane ponad ${needed / 1000000} MB. Zamknij inne aplikacje.")
                throw IllegalStateException("Insufficient model memory")
            }
            LlamaModelFile(file) {
                check(file.length() == part.size && file.lastModified() == modified && file.canonicalFile == file) {
                    report("Plik GGUF zmienił się w czasie weryfikacji.")
                    "Model file changed"
                }
                check(testing || activeQwen(context) == pack)
            }
        }, bridgeFactory = {
            RemoteModelBridge(context.applicationContext, if (pack.onnx) pack.parts.last().name else null,
                safe || paged || options.mmap, if (safe) 16 else (preset?.bits ?: options.keyBits),
                if (safe || paged) 0 else layers, pack.isDistill38, safe && pack.isDistill38, report = engineReport,
                onnxBackend = backend, benchmark = benchmark, retryableLoad = retryableLoad,
                onPrepared = if (testing && paged) ({ label: String -> processLabel = label }) else null,
                onWindow = if (!testing) ({ actual: Int ->
                    prefs.edit().putString("last_window_model", pack.key).putInt("last_window", actual).apply()
                }) else null,
                fixedWindow = !testing,
                pagedBatch = if (safe && !pack.onnx) 64 else (preset?.batch ?: 0),
                adaptiveOutput = longReply || paged || !testing, mode = when {
                    !supportsThinking -> 0
                    !testing && prefs.getBoolean("native_thinking", true) -> 2
                    else -> 1
                })
        }, contextTokens = tokens,
            threads = LocalInferenceResources.threads(if (paged) minOf(4, threads) else threads))
    }

    private fun autoLayers(state: PadSnapshot) = PadAcceleration.layers(
        state.available, state.threshold, pack.parts.first().size, state.thermal ?: -1, state.low)

    suspend fun activate(report: (String) -> Unit = {}): Boolean = activateInternal(false, report)

    suspend fun activateIfEmpty(report: (String) -> Unit): Boolean = activateInternal(true, report)

    private suspend fun activateInternal(onlyIfEmpty: Boolean, report: (String) -> Unit): Boolean = LocalInferenceAdmission.shared.runOrBusy({
        report("Silnik jest zajęty. Zakończ poprzednie generowanie.")
        false
    }) {
        if (onlyIfEmpty && activeQwen(context) != null) return@runOrBusy false
        val options = PadOptions.read(context)
        val preset = pagingPreset()
        val paged = preset != null
        var layers = if (paged || pack.onnx || (!options.autoGpu && options.gpuLayers == 0) ||
            !LlamaJniBridge.vulkanBuilt()) 0 else if (options.autoGpu) {
            val state = withContext(Dispatchers.IO) { PadSnapshot.read(context) }
            autoLayers(state)
        } else options.gpuLayers
        if (options.autoGpu && layers > 0) report("Test Vulkan • $layers warstw")
        var safe = false
        val preflightFailure = java.util.concurrent.atomic.AtomicBoolean(false)
        val diagnostic: (String) -> Unit = { reason ->
            preflightFailure.set(true)
            report(reason)
        }
        processLabel = ""
        val timeout = if (pack.parts.first().size >= 1_000_000_000L) 300_000L else 120_000L
        val mode = if (pack.onnx) onnxMode() else "CPU"
        var backend = if (mode in QnnHtp.backends) mode else "CPU"
        var scores = ""
        val compare = if (pack.onnx) mode == "AUTO" else options.autoGpu && layers > 0
        suspend fun checkCandidate(count: Int, name: String, strict: Boolean) =
            LlamaGenerationCheck.check(provider(1024, 2, true, diagnostic, false, count, report,
                preset = preset, backend = name, benchmark = strict),
                id, polishCheck = pack.isBielik, timeoutMs = timeout)
        var result = if (compare) {
            val variants = if (pack.onnx) listOf("CPU") + QnnHtp.backends.keys
                else listOf("CPU") + listOf(2, 4, 8).filter { it <= layers }.map { "VK$it" }
            val race = BackendRace()
            val failed = mutableSetOf<String>()
            for (name in variants + variants.reversed()) {
                currentCoroutineContext().ensureActive()
                if (name in failed) continue
                val snapshot = withContext(Dispatchers.IO) { PadSnapshot.read(context) }
                val count = name.removePrefix("VK").toIntOrNull() ?: 0
                if (snapshot.low || (snapshot.thermal ?: 0) >= 3 || (count > 0 && count > autoLayers(snapshot))) {
                    failed.add(name)
                    continue
                }
                report("Pomiar • $name")
                val started = System.nanoTime()
                val trial = checkCandidate(count, if (pack.onnx) name else "CPU", true)
                val elapsed = System.nanoTime() - started
                if (preflightFailure.get()) return@runOrBusy false
                if (trial == LlamaGenerationCheckResult.GENERATED_TEXT) race.record(name, elapsed)
                else failed.add(name)
            }
            val winner = race.winner()
            if (winner == null) {
                if (pack.onnx) {
                    report("Brak dwóch poprawnych prób. Sprawdź pamięć i temperaturę.")
                    return@runOrBusy false
                }
                layers = 0
                LlamaGenerationCheckResult.FAILED
            } else {
                layers = winner.removePrefix("VK").toIntOrNull() ?: 0
                backend = if (pack.onnx) winner else "CPU"
                scores = " • średnio: " + race.summary() +
                    if (failed.isEmpty()) "" else " • pominięto: " + failed.joinToString()
                LlamaGenerationCheckResult.GENERATED_TEXT
            }
        } else checkCandidate(layers, backend, backend != "CPU")
        if (pack.onnx && backend != "CPU" && !preflightFailure.get() &&
            result != LlamaGenerationCheckResult.GENERATED_TEXT) {
            backend = "CPU"
            scores = " • wybrany QNN niedostępny"
            result = checkCandidate(0, backend, false)
        }
        if (!preflightFailure.get() && !pack.onnx &&
            (result == LlamaGenerationCheckResult.FAILED || result == LlamaGenerationCheckResult.NO_RESULT)) {
            currentCoroutineContext().ensureActive()
            val state = withContext(Dispatchers.IO) { PadSnapshot.read(context) }
            if (state.low || (state.thermal ?: 0) >= 3) {
                report("Próba CPU wstrzymana z powodu niskiej pamięci lub wysokiej temperatury.")
                return@runOrBusy false
            }
            report("Ponawiam test GGUF na CPU • mmap • FP16 • 64/32")
            safe = true
            result = LlamaGenerationCheck.check(provider(1024, 2, true, diagnostic, true, 0, engineReport = diagnostic, preset = preset),
                id, polishCheck = pack.isBielik, timeoutMs = timeout)
        }
        activationMode = when {
            pack.onnx -> QnnHtp.labels[backend] ?: "CPU"
            preset != null -> if (safe) "CPU • mmap • FP16 • 64/32" else "CPU • mmap • profil " + preset.describe(ggufWindow(prefs.getInt(GGUF_CONTEXT, 0), AssistantPreferences.replyProfile(context).contextTokens))
            safe -> "Tryb zgodności • CPU, FP16, mmap" + if (pack.isDistill38) ", ChatML" else ""
            layers > 0 -> "Vulkan • zlecone warstwy: $layers"
            else -> "CPU"
        } + processLabel + scores
        if (result != LlamaGenerationCheckResult.GENERATED_TEXT) {
            if (!preflightFailure.get()) report(when (result) {
                LlamaGenerationCheckResult.TIMED_OUT -> "Przekroczono czas testu generowania."
                LlamaGenerationCheckResult.NO_RESULT -> "Nie uzyskano poprawnej odpowiedzi kontrolnej."
                else -> "Test silnika nie powiódł się. Sprawdź diagnostykę AI."
            })
            false
        }
        else withContext(Dispatchers.IO) {
            if (onlyIfEmpty && (activeQwen(context) != null || selectablePack(pack.key) != pack)) return@withContext false
            context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE)
                .edit().putString("checked", pack.key)
                .putString("safe_pack", if (safe) pack.key else null)
                .putString("tested_onnx", backend)
                .putString("tested_mode", mode)
                .putString("tested_hash", pack.parts.first().hash)
                .putBoolean("tested_auto", options.autoGpu)
                .putInt("tested_layers", if (safe) 0 else layers).commit().also {
                    if (!it) report("Nie udało się zapisać wyboru modelu.")
                }
        }
    }

    suspend fun reply(question: String, history: List<pl.gov.obywatel.android.ai.assistant.domain.LlmMessage>, preview: (String) -> Unit, metrics: (LocalReplyMetrics) -> Unit): String? =
        LocalInferenceAdmission.shared.runOrBusy({ null }) {
            lastFailure = null
            if (question.length > 120_000 && !pack.onnx)
                return@runOrBusy "Tekst przekracza 120 000 znaków. Podziel go na mniejsze dokumenty."
            val requested = AssistantPreferences.replyProfile(context)
            val snapshot = withContext(Dispatchers.IO) { PadSnapshot.read(context) }
            val preset = pagingPreset()
            val longReply = supportsThinking && prefs.getBoolean("long_qwen", true)
            val selectedOutput = prefs.getInt("qwen_max_output", 0)
            val profile = if (pack.onnx) limitedProfile(requested, 2048) else requested
            val window = if (pack.onnx) profile.contextTokens
                else ggufWindow(prefs.getInt(GGUF_CONTEXT, 0), profile.contextTokens)
            if (!pack.onnx && (snapshot.low || (snapshot.thermal ?: 0) >= 4)) {
                lastFailure = "Android zgłasza brak pamięci lub przegrzanie. Zachowano okno $window tokenów."
                return@runOrBusy null
            }
            val resumes = if (extractOnly) 0 else prefs.getInt("generation_resumes", ReplyContinuation.DEFAULT)
            suspend fun complete(prompt: String, turns: List<LlmMessage>, english: Boolean): String? {
                val show: (String) -> Unit = if (english) { _ -> Unit } else preview
                return ReplyContinuation.run(prompt, turns, profile, resumes, english, show, metrics) generate@{ input, prior, progress, record ->
                    val now = withContext(Dispatchers.IO) { PadSnapshot.read(context) }
                    if (now.low || (now.thermal ?: 0) >= 4 || activeQwen(context) != pack) return@generate null
                    val threads = AssistantPreferences.effectiveInferenceThreads(context)
                    val config = PadOptions.read(context)
                    val tested = prefs.getInt("tested_layers", 0)
                    val useGpu = !pack.onnx && preset == null && (now.thermal ?: 0) < 3 &&
                        tested in 1..8 && prefs.getBoolean("tested_auto", false) == config.autoGpu &&
                        (if (config.autoGpu) tested <= autoLayers(now) else tested == config.gpuLayers) &&
                        LlamaJniBridge.vulkanBuilt()
                    val retry = java.util.concurrent.atomic.AtomicBoolean(false)
                    val alreadySafe = prefs.getString("safe_pack", null) == pack.key
                    suspend fun runModel(compatibility: Boolean): String? {
                        val engine = provider(window, when {
                            (now.thermal ?: 0) >= 3 || now.low -> minOf(2, threads)
                            now.thermal == null || now.thermal >= 2 -> minOf(4, threads)
                            else -> threads
                        }, false, safe = compatibility, preset = preset, retryableLoad = { retry.set(true) },
                            engineReport = { lastFailure = "$it Okno: $window tokenów." }, report = { lastFailure = "$it Wybrane okno: $window tokenów." },
                            longReply = longReply, layers = if (useGpu) tested else 0,
                            backend = if (pack.onnx && (now.thermal ?: 0) < 3 &&
                                prefs.getString("tested_mode", null) == onnxMode() &&
                                prefs.getString("tested_hash", null) == pack.parts.first().hash)
                                prefs.getString("tested_onnx", "CPU") ?: "CPU" else "CPU")
                        return LlamaLocalReply.generate(engine, id, input, prior, onPreview = progress, onMetrics = record,
                            profile = profile, longReply = longReply, selectedOutput = selectedOutput, flexible = !pack.onnx)
                    }
                    val answer = runModel(alreadySafe)
                    if (answer != null || pack.onnx || alreadySafe || !retry.get()) return@generate answer
                    currentCoroutineContext().ensureActive()
                    val refreshed = withContext(Dispatchers.IO) { PadSnapshot.read(context) }
                    if (refreshed.low || (refreshed.thermal ?: 0) >= 3 || activeQwen(context) != pack)
                        return@generate null
                    // Retry only before generation, without changing the user-selected window.
                    retry.set(false)
                    val recovered = runModel(true)
                    if (!recovered.isNullOrBlank() && activeQwen(context) == pack) {
                        prefs.edit().putString("safe_pack",pack.key).putInt("tested_layers",0).apply()
                        lastFailure = null
                    }
                    recovered
                }
            }
            if (extractOnly || !pack.isQwenFamily() || !ModelJson.translating(context)) {
                complete(question, history, false)
            } else {
                val input = try {
                    withTranslator(TranslateLanguage.POLISH, TranslateLanguage.ENGLISH) { client ->
                        val prompt = client.translate(question).await()
                        val turns = (if (!pack.onnx) LlamaLocalReply.contextHistory(history, prompt.length)
                            else LlamaLocalReply.boundedHistory(history, profile)).map { message ->
                            val part = message.content.single() as LlmContentPart.PlainText
                            LlmMessage(message.role, listOf(LlmContentPart.PlainText(client.translate(part.text).await())))
                        }
                        prompt to turns
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    return@runOrBusy "Nie udało się przetłumaczyć pytania. Sprawdź Wi-Fi lub wyłącz tłumaczenie ML Kit."
                }
                if (input.first.isBlank() || input.first.length > (if (!pack.onnx) 120_000 else profile.questionChars))
                    return@runOrBusy "Po tłumaczeniu pytanie jest puste lub przekracza limit profilu."
                val answer = complete(input.first, input.second, true) ?: return@runOrBusy null
                try {
                    withTranslator(TranslateLanguage.ENGLISH, TranslateLanguage.POLISH) {
                        it.translate(answer).await().also { text -> require(text.isNotBlank()) }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { "Nie udało się przetłumaczyć odpowiedzi. Oryginał:\n$answer" }
            }
        }
}

internal fun QwenPack.isQwenFamily() =
    repo.contains("qwen", ignoreCase = true) || parts.first().name.contains("qwen", ignoreCase = true)

private suspend fun <T> withTranslator(from: String, to: String, block: suspend (Translator) -> T): T {
    val client = Translation.getClient(TranslatorOptions.Builder()
        .setSourceLanguage(from).setTargetLanguage(to).build())
    try {
        client.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build()).await()
        return block(client)
    } finally {
        client.close()
    }
}
