// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.app.ActivityManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyProfile

internal enum class PadMode(val label: String) {
    NORMAL("Standardowy • fizyczny RAM"),
    PAD("Xiaomi Pad 6 • 8 GB RAM"),
    SWAP("Xiaomi Pad 6 • 8 + 8 GB • kontrola wymiany"),
    LARGE("Duże modele • eksperymentalny")
}

internal data class PadOptions(val mode: PadMode, val keyBits: Int, val mmap: Boolean, val gpuLayers: Int = 0, val autoGpu: Boolean = false) {
    fun save(context: Context) {
        context.getSharedPreferences("pad_llm", Context.MODE_PRIVATE).edit()
            .putString("mode", mode.name).putInt("bits", keyBits).putBoolean("map", mmap)
            .putBoolean("autoGpu", autoGpu).putInt("gpuLayers", gpuLayers).apply()
    }
    companion object {
        fun read(context: Context): PadOptions {
            val p = context.getSharedPreferences("pad_llm", Context.MODE_PRIVATE)
            val mode = PadMode.entries.firstOrNull { it.name == p.getString("mode", null) } ?: PadMode.NORMAL
            return PadOptions(mode, p.getInt("bits", 16).takeIf { it == 4 || it == 8 } ?: 16,
                p.getBoolean("map", true), p.getInt("gpuLayers", 0).coerceIn(0, 8), p.getBoolean("autoGpu", false))
        }
    }
}

internal fun systemSwap(mem: String, fallback: () -> String): Pair<Long?, Long?> {
    val total = procKiB(mem, "SwapTotal")
    val free = procKiB(mem, "SwapFree")
    if (total != null && free != null && free in 0L..total) return total to free
    return runCatching {
        val lines = fallback().trim().lines()
        require(lines.first().startsWith("Filename"))
        var size = 0L
        var used = 0L
        for (line in lines.drop(1)) {
            val fields = line.trim().split(Regex("\\s+"))
            require(fields.size >= 5)
            val capacity = fields[fields.size - 3].toLong()
            val occupied = fields[fields.size - 2].toLong()
            require(occupied in 0L..capacity && capacity <= Long.MAX_VALUE / 1024 - size)
            size += capacity
            used += occupied
        }
        size * 1024 to (size - used) * 1024
    }.getOrNull() ?: (total to null)
}

internal fun procKiB(text: String, key: String): Long? {
    val fields = text.lineSequence().firstOrNull { it.startsWith("$key:") }
        ?.substringAfter(':')?.trim()?.split(Regex("\\s+")) ?: return null
    if (fields.size != 2 || fields[1] != "kB") return null
    return fields[0].toLongOrNull()?.takeIf { it in 0..Long.MAX_VALUE / 1024 }?.times(1024)
}

internal data class PadSnapshot(
    val total: Long, val available: Long, val threshold: Long, val low: Boolean,
    val swap: Long?, val free: Long?, val thermal: Int?, val pss: Long?, val rss: Long?
) {
    fun cap(mode: PadMode, required: Long): Int {
        if (mode == PadMode.NORMAL) return 40960
        val margin = available - threshold - required
        val pressure = mode == PadMode.SWAP && swap != null && swap > 0 &&
            free != null && free < swap / 8
        return when {
            low || margin < 256_000_000L || (thermal ?: 0) >= 3 -> 1024
            pressure || margin < 768_000_000L || mode == PadMode.LARGE -> 2048
            else -> 4096
        }
    }

    companion object {
        fun read(context: Context, process: Boolean = false): PadSnapshot {
            val info = ActivityManager.MemoryInfo()
            requireNotNull(context.getSystemService(ActivityManager::class.java)).getMemoryInfo(info)
            fun proc(path: String) = runCatching { File(path).bufferedReader().use { it.readText() } }.getOrDefault("")
            val mem = proc("/proc/meminfo")
            val exchange = systemSwap(mem) { proc("/proc/swaps") }
            val heat = if (Build.VERSION.SDK_INT >= 29) runCatching {
                context.getSystemService(PowerManager::class.java)?.currentThermalStatus
            }.getOrNull() else null
            return PadSnapshot(procKiB(mem, "MemTotal") ?: info.totalMem,
                minOf(info.availMem, procKiB(mem, "MemAvailable") ?: info.availMem),
                info.threshold, info.lowMemory, exchange.first, exchange.second, heat,
                if (process) runCatching { Debug.getPss() * 1024L }.getOrNull() else null,
                if (process) procKiB(proc("/proc/self/status"), "VmRSS") else null)
        }
    }
}

// Even the normal profile must respect OS pressure. Reserve weight memory before KV.
internal enum class ModelAdmission { FULL, MAPPED_CPU, BLOCKED }

internal fun QwenPack.admission(memory: PadSnapshot, options: PadOptions): ModelAdmission {
    if (memory.low || memory.available <= memory.threshold) return ModelAdmission.BLOCKED
    if (fitsAvailable(memory.available, memory.threshold)) return ModelAdmission.FULL
    if (options.mode !in setOf(PadMode.SWAP, PadMode.LARGE) || !options.mmap ||
        memory.total < 6_000_000_000L || (memory.thermal ?: 0) >= 3 ||
        (memory.swap != null && memory.swap > 0 && memory.free != null && memory.free < memory.swap / 8))
        return ModelAdmission.BLOCKED
    val part = parts.singleOrNull() ?: return ModelAdmission.BLOCKED
    if (repo.substringAfter('/') !in setOf("Qwen3-1.7B-GGUF", "Qwen3-4B-GGUF", "Qwen3-8B-GGUF") ||
        part.size !in 1_000_000_000L..5_200_000_000L) return ModelAdmission.BLOCKED
    val large = part.size > 2_600_000_000L
    if (large && (memory.total < 7_000_000_000L || (memory.free ?: 0L) < 1_000_000_000L))
        return ModelAdmission.BLOCKED
    // File-backed pages are reclaimable. Never add swap to physical RAM.
    val minimum = requiredRam - minOf(part.size / 4, if (large) 1_200_000_000L else 512_000_000L)
    return if (memory.available - memory.threshold > minimum) ModelAdmission.MAPPED_CPU
        else ModelAdmission.BLOCKED
}

internal fun QwenPack.ramInfo(memory: PadSnapshot): String =
    "RAM dostępny ${memory.available / 1000000} MB, próg Androida ${memory.threshold / 1000000} MB, " +
        "pliki ${parts.sumOf { it.size } / 1000000} MB, rezerwa silnika ${reserveBytes / 1000000} MB."

internal fun modelContextCap(snapshot: PadSnapshot, mode: PadMode, required: Long, safe: Boolean): Int {
    val margin = snapshot.available - snapshot.threshold - required
    val ceiling = when {
        safe || snapshot.low || margin < 256_000_000L || (snapshot.thermal ?: 0) >= 3 -> 1024
        margin < 768_000_000L -> 2048
        margin < 1_500_000_000L -> 4096
        margin < 2_500_000_000L -> 8192
        else -> 40960
    }
    return minOf(ceiling, snapshot.cap(mode, required))
}

internal fun limitedProfile(requested: LocalReplyProfile, cap: Int): LocalReplyProfile =
    if (requested.contextTokens <= cap) requested
    else LocalReplyProfile.entries.last { it.contextTokens <= cap }

@Composable
internal fun PadSettings(context: Context, requested: LocalReplyProfile) {
    val prefs = remember(context) { context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE) }
    var legal by remember(prefs) { mutableStateOf(prefs.getBoolean(LEGAL_CONTEXT_ENABLED, true)) }
    Text("Korzystaj z Informacji prawnych w rozmowie lokalnej")
    Switch(checked = legal, onCheckedChange = {
        legal = it
        prefs.edit().putBoolean(LEGAL_CONTEXT_ENABLED, it).apply()
    })
    Text("Zmiana dotyczy kolejnych pytań. Wcześniejsze odpowiedzi pozostają w historii.")
    var manual by remember(prefs) { mutableIntStateOf(prefs.getInt(GGUF_CONTEXT, 0)) }
    var openWindow by remember { mutableStateOf(false) }
    TextButton(onClick = { openWindow = true }) {
        Text("Stały kontekst GGUF • " + if (manual == 0) "z profilu odpowiedzi (${requested.contextTokens})" else "$manual tokenów")
        DropdownMenu(expanded = openWindow, onDismissRequest = { openWindow = false }) {
            contextSizes.forEach { size ->
                DropdownMenuItem(text = { Text(if (size == 0) "Z profilu odpowiedzi" else "$size tokenów") }, onClick = {
                    manual = size
                    prefs.edit().putInt(GGUF_CONTEXT, size).apply()
                    openWindow = false
                })
            }
        }
    }
    Text("Jeśli zabraknie pamięci, generowanie zatrzyma się bez zmiany okna. Duże okna mogą spowodować zamknięcie aplikacji.")
    var options by remember { mutableStateOf(PadOptions.read(context)) }
    var sample by remember { mutableStateOf<PadSnapshot?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) {
        sample = withContext(Dispatchers.IO) { PadSnapshot.read(context, true) }
    }
    fun update(next: PadOptions) {
        next.save(context)
        options = next
    }
    Text("Zarządzanie pamięcią LLM • ${Build.MODEL}")
    PadMode.entries.forEach { mode ->
        TextButton(onClick = { update(options.copy(mode = mode)) }) {
            Text((if (mode == options.mode) "✓ " else "") + mode.label)
        }
    }
    Text("Android zarządza pamięcią wymiany. Profil pamięci nie zmniejsza okna pobranych modeli GGUF.")
    Text("Na początek wybierz Qwen3 4B Q4_K_M i profil Poczta (4096). Dla 8B zacznij od 1024. Modele 14B i 32B mogą przekroczyć budżet.")
    Text("GGUF • mapowanie mmap bez blokowania stron")
    Switch(checked = options.mmap, onCheckedChange = { update(options.copy(mmap = it)) })
    val gpuBuild = remember {
        try { pl.gov.obywatel.android.ai.assistant.data.LlamaJniBridge.vulkanBuilt() }
        catch (_: LinkageError) { false }
    }
    if (BuildConfig.QNN_INCLUDED) {
        val prefs = remember { context.getSharedPreferences("pad_llm", 0) }
        var mode by remember { mutableStateOf(prefs.getString("onnxMode",
            if (prefs.getBoolean("qnnOnnx", false)) "QNN" else "CPU")) }
        Text("Czat i agent ONNX • wybierz tryb, potem Testuj i aktywuj. Automatyczny pomiar wykonuje po dwie próby i może potrwać kilka minut.")
        (mapOf("AUTO" to "Porównaj CPU i QNN", "CPU" to "CPU") + QnnHtp.labels).forEach { (id, label) ->
            TextButton(onClick = {
                mode = id
                prefs.edit().putString("onnxMode", id).apply()
            }) { Text((if (mode == id) "✓ " else "") + label) }
        }
        Text("Bielik GGUF • tylko CPU i Vulkan. QNN wymaga zgodnego modelu ONNX.")
    }
    if (gpuBuild) {
        Text("Vulkan • eksperymentalnie. Po zmianie ponownie testuj i aktywuj GGUF. GPU współdzieli RAM.")
        TextButton(onClick = { update(options.copy(autoGpu = true, gpuLayers = 0, mmap = true)) }) {
            Text((if (options.autoGpu) "✓ " else "") + "Xiaomi Pad 6 • porównaj CPU i Vulkan (2, 4, 8 warstw)")
        }
        Text("Testuj i aktywuj porównuje dostępne warianty po dwa razy. Pomiar obejmuje uruchomienie i odpowiedź kontrolną. Przy spadku zapasu wraca do CPU.")
        listOf(0, 2, 4, 8).forEach { layers ->
            TextButton(onClick = { update(options.copy(gpuLayers = layers, autoGpu = false)) }) {
                Text((if (!options.autoGpu && options.gpuLayers == layers) "✓ " else "") +
                    (if (layers == 0) "CPU" else "Vulkan • warstwy: $layers"))
            }
        }
    } else Text("Wersja CPU • Vulkan wymaga kompilacji z obsługą GPU.")
    Text("Pamięć kluczy K dla Qwen2/3 • wartości V pozostają FP16. Q8 i Q4 są eksperymentalne. W razie błędu wróć do FP16.")
    listOf(16, 8, 4).forEach { bits ->
        TextButton(onClick = { update(options.copy(keyBits = bits)) }) {
            Text((if (bits == options.keyBits) "✓ " else "") + if (bits == 16) "FP16" else "Q${bits}_0")
        }
    }
    sample?.let { s ->
        fun mb(bytes: Long?) = bytes?.let { "${it / 1000000} MB" } ?: "brak danych"
        Text("RAM dostępny / całkowity • ${mb(s.available)} / ${mb(s.total)}")
        Text("Wymiana wolna / całkowita • ${mb(s.free)} / ${mb(s.swap)}")
        Text("Interfejs aplikacji PSS / RSS • ${mb(s.pss)} / ${mb(s.rss)}")
        Text("Presja RAM • " + (if (s.low) "wysoka" else "normalna") +
            " • stan termiczny Androida (0–6) " + (s.thermal?.toString() ?: "brak danych"))
        activeQwen(context)?.let { pack ->
            val window = if (pack.onnx) limitedProfile(requested, 2048).contextTokens
                else ggufWindow(manual, requested.contextTokens)
            Text("${pack.title} • pliki ${mb(pack.parts.sumOf { it.size })} • kontekst do $window tokenów")
        }
    }
    var copied by remember { mutableStateOf(false) }
    TextButton(onClick = {
        val config = org.json.JSONObject()
            .put("mode", options.mode.name).put("mmap", options.mmap)
            .put("autoVulkan", gpuBuild && options.autoGpu)
            .put("testedLayers", context.getSharedPreferences("local_qwen_v1", 0).getInt("tested_layers", 0))
            .put("requestedGpuLayers", if (gpuBuild) options.gpuLayers else 0)
            .put("keyBits", options.keyBits).put("valueBits", 16)
            .put("contextTokens", requested.contextTokens)
            .put("threads", AssistantPreferences.inferenceThreads(context))
            .put("model", activeQwen(context)?.title ?: org.json.JSONObject.NULL)
        context.getSystemService(android.content.ClipboardManager::class.java)?.let {
            it.setPrimaryClip(android.content.ClipData.newPlainText("LLM", config.toString(2)))
            copied = true
        }
    }) { Text(if (copied) "Skopiowano ustawienia • kopiuj ponownie" else "Kopiuj ustawienia wydajności JSON") }
    TextButton(onClick = { refresh++ }) { Text("Odśwież pomiar") }
}
