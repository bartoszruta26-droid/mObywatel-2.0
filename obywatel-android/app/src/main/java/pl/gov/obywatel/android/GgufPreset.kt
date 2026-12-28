// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File

internal const val GGUF_PRESET = "gguf_preset_v1"

internal enum class GgufPreset(val label: String, val tokens: Int, val batch: Int, val bits: Int) {
    SMALL("1,7B", 4096, 256, 8),
    MEDIUM("4B", 2048, 128, 8),
    LARGE("8B", 1024, 64, 4);

    val description get() = describe(0)
    fun describe(manual: Int) = "$label • cel ${manual.takeIf { it > 0 } ?: tokens} tokenów • partia $batch/${batch / 2} • KV Q$bits"

    companion object {
        fun choose(setting: String?, filename: String, bytes: Long): GgufPreset {
            values().firstOrNull { it.name == setting }?.let { return it }
            val billions = Regex("""(?i)(?:^|[^a-z0-9])(\d+(?:\.\d+)?)b(?:[^a-z0-9]|$)""")
                .find(filename)?.groupValues?.get(1)?.toDoubleOrNull()
            return when {
                bytes >= 4_000_000_000L || (billions ?: 0.0) >= 7 -> LARGE
                bytes >= 1_800_000_000L || (billions ?: 0.0) >= 3 -> MEDIUM
                else -> SMALL
            }
        }
    }
}

internal fun QwenPack.preset(setting: String?) =
    GgufPreset.choose(setting, parts.first().name, parts.first().size)

internal data class SwapStats(val totalKiB: Long, val freeKiB: Long) {
    companion object {
        fun parse(lines: Sequence<String>): SwapStats? {
            var total: Long? = null
            var free: Long? = null
            val pattern = Regex("""(SwapTotal|SwapFree):\s+(\d+)\s+kB""")
            for (line in lines) {
                val match = pattern.matchEntire(line.trim()) ?: continue
                val value = match.groupValues[2].toLongOrNull() ?: return null
                if (match.groupValues[1] == "SwapTotal") total = value else free = value
            }
            val size = total ?: return null
            val available = free ?: return null
            return if (available in 0L..size) SwapStats(size, available) else null
        }

        fun read(): SwapStats? = try {
            File("/proc/meminfo").useLines { parse(it) }
        } catch (_: java.io.IOException) { null }
          catch (_: SecurityException) { null }
    }
}

// Snapshot for the entire app process while the prompt and weights are still live.
internal fun processMemoryLabel(): String = try {
    File("/proc/self/status").useLines { lines ->
        val fields = lines.filter { it.startsWith("VmRSS:") || it.startsWith("VmSwap:") }
            .associate { it.substringBefore(':') to it.substringAfter(':').trim().substringBefore(' ').toLongOrNull() }
        val rss = fields["VmRSS"] ?: return@useLines ""
        val swap = fields["VmSwap"]?.let { ", wymiana procesu ${it / 1024} MiB" }.orEmpty()
        " • proces aplikacji po pytaniu kontrolnym: RSS ${rss / 1024} MiB$swap"
    }
} catch (_: java.io.IOException) { "" }
  catch (_: SecurityException) { "" }
