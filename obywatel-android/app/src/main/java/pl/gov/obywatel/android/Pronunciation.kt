// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.Locale

internal class Pronunciation private constructor(private val entries: Map<String, String>) {
    private val pattern = if (entries.isEmpty()) null else Regex(
        """(?<![\p{L}\p{N}_])(?:${entries.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }})(?![\p{L}\p{N}_])"""
    )
    fun apply(text: String): String = pattern?.replace(text) { entries.getValue(it.value) } ?: text

    companion object {
        const val KEY = "polish_dictionary_v1"
        fun parse(source: String): Pronunciation {
            require(source.length <= 4096) { "Słownik może zawierać do 4096 znaków" }
            val entries = mutableMapOf<String, String>()
            source.lineSequence().forEachIndexed { index, raw ->
                if (raw.isBlank()) return@forEachIndexed
                val key = raw.substringBefore('=').trim()
                val value = raw.substringAfter('=', "").trim()
                require(key.length in 1..48 && value.length in 1..120 && key !in entries && '=' !in value) {
                    "Wiersz ${index+1} wymaga unikalnego hasła i wymowy w formacie hasło=wymowa"
                }
                entries[key] = value
            }
            require(entries.size <= 64) { "Maksymalnie 64 hasła" }
            return Pronunciation(entries)
        }
    }
}

internal fun synthesisReport(elapsedMs: Long, audioSamples: Int): String {
    require(audioSamples > 0 && elapsedMs >= 0)
    val seconds = audioSamples / 24000.0
    val time = elapsedMs / 1000.0
    return String.format(Locale.forLanguageTag("pl-PL"),
        "Synteza %.2f s • nagranie %.2f s • RTF %.2f", time, seconds, time / seconds)
}
