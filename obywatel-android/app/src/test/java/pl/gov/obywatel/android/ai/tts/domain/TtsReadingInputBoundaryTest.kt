// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Test

class TtsReadingInputBoundaryTest {
    @Test fun explicitUtf16BoundaryCases() {
        val pair = "\uD83D\uDE42"
        val cases = listOf(
            Triple("", 1, ""),
            Triple("a", 1, "a"),
            Triple("ab", 1, "a"),
            Triple(pair, 1, ""),
            Triple(pair, 2, pair),
            Triple("a$pair", 2, "a"),
            Triple("a$pair", 3, "a$pair"),
            Triple("$pair$pair", 3, pair),
            Triple("a\u0301b", 2, "a\u0301"),
            Triple("a\r\nb", 3, "a\r\n")
        )
        for ((source, limit, expected) in cases) {
            val result = limitReadingInput(source, limit)
            check(result.text == expected)
            check(result.truncated == (source.length > limit))
            check(result.text.length <= limit)
        }
    }

    @Test fun defaultBudgetAtSupplementaryBoundary() {
        val prefix = "a".repeat(READING_INPUT_LIMIT_UTF16 - 1)
        val pair = "\uD83D\uDE42"
        val result = limitReadingInput(prefix + pair)
        check(result.text == prefix)
        check(result.truncated)
        val exact = limitReadingInput(prefix + "b")
        check(exact.text.length == READING_INPUT_LIMIT_UTF16)
        check(!exact.truncated)
    }
}
