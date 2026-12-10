// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.dictation
internal data class DictationInsertionTarget(val source: String, val start: Int, val end: Int)
internal data class DictationInsertion(val text: String, val cursor: Int)
internal fun insertDictationSuggestion(source: String, start: Int, end: Int, target: DictationInsertionTarget?, suggestion: String): DictationInsertion {
    val anchor = target?.takeIf { it.source == source }
    val first = anchor?.start ?: start
    val last = anchor?.end ?: end
    val from = minOf(first, last).coerceIn(0, source.length)
    val to = maxOf(first, last).coerceIn(from, source.length)
    return DictationInsertion(source.replaceRange(from, to, suggestion), from + suggestion.length)
}
