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

internal data class PadOptions(val mode: PadMode, val keyBits: Int, val mmap: Boolean, val gpuLayers: Int = 0) {
    fun save(context: Context) {
        context.getSharedPreferences("pad_llm", Context.MODE_PRIVATE).edit()
            .putString("mode", mode.name).putInt("bits", keyBits).putBoolean("map", mmap)
            .putInt("gpuLayers", gpuLayers).apply()
    }
    companion object {
        fun read(context: Context): PadOptions {
            val p = context.getSharedPreferences("pad_llm", Context.MODE_PRIVATE)
            val mode = PadMode.entries.firstOrNull { it.name == p.getString("mode", null) } ?: PadMode.NORMAL
            return PadOptions(mode, p.getInt("bits", 16).takeIf { it == 4 || it == 8 } ?: 16,
                p.getBoolean("map", true), p.getInt("gpuLayers", 0).coerceIn(0, 8))
        }
    }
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
            val heat = if (Build.VERSION.SDK_INT >= 29) runCatching {
                context.getSystemService(PowerManager::class.java)?.currentThermalStatus
            }.getOrNull() else null
            return PadSnapshot(procKiB(mem, "MemTotal") ?: info.totalMem,
                minOf(info.availMem, procKiB(mem, "MemAvailable") ?: info.availMem),
                info.threshold, info.lowMemory, procKiB(mem, "SwapTotal"), procKiB(mem, "SwapFree"), heat,
                if (process) runCatching { Debug.getPss() * 1024L }.getOrNull() else null,
                if (process) procKiB(proc("/proc/self/status"), "VmRSS") else null)
        }
    }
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
    if (gpuBuild) {
        Text("Vulkan • eksperymentalnie. Po zmianie ponownie testuj i aktywuj GGUF. GPU współdzieli RAM.")
        listOf(0, 2, 4, 8).forEach { layers ->
            TextButton(onClick = { update(options.copy(gpuLayers = layers)) }) {
                Text((if (options.gpuLayers == layers) "✓ " else "") +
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
        Text("Proces PSS / RSS • ${mb(s.pss)} / ${mb(s.rss)}")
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
