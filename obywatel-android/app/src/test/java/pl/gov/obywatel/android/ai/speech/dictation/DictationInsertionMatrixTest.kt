// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.dictation

import org.junit.Test

class DictationInsertionMatrixTest {
    @Test fun selectionAndAnchorMatrixAgreesWithCodePointBoundaries() {
        val sources = listOf("", "A stary Z", "🦊x", "x🦊🧪y", "Ła\u0301🦊")
        val suggestions = listOf("", "nowy", "🧪")
        var cases = 0
        for (source in sources) {
            var offset = 0
            val boundaries = mutableListOf(0)
            for (point in source.codePoints().toArray()) {
                offset += Character.charCount(point)
                boundaries.add(offset)
            }
            for (first in -2..source.length + 2) for (last in -2..source.length + 2) {
                val left = minOf(first, last).coerceIn(0, source.length)
                val right = maxOf(first, last).coerceIn(0, source.length)
                val end = boundaries.first { it >= right }
                val start = if (left == right) end else boundaries.last { it <= left }
                for (suggestion in suggestions) {
                    val expected = DictationInsertion(
                        source.substring(0, start) + suggestion + source.substring(end),
                        start + suggestion.length
                    )
                    val results = listOf(
                        insertDictationSuggestion(source, first, last, null, suggestion),
                        insertDictationSuggestion(source, first, last,
                            DictationInsertionTarget(source + "!", 0, 0), suggestion),
                        insertDictationSuggestion(source, source.length, source.length,
                            DictationInsertionTarget(source, first, last), suggestion)
                    )
                    for (result in results) {
                        check(result == expected) { "Unexpected selection result at case $cases" }
                        check(result.text.codePoints().noneMatch { it in 0xD800..0xDFFF })
                        check(result.cursor in 0..result.text.length)
                        cases++
                    }
                }
            }
        }
        check(cases == 4554) { "Unexpected matrix size: $cases" }
    }
}
