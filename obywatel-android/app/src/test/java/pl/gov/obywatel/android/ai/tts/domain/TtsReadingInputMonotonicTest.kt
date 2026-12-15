// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Test

class TtsReadingInputMonotonicTest {
    @Test fun growingBudgetRetainsEveryPreviouslyAcceptedCodePoint() {
        val alphabet = listOf("a", "ł", "\u0301", "\uD83D\uDE42", "\n")
        var sources = listOf("")
        var checks = 0
        repeat(5) {
            for (source in sources) {
                var previous = ""
                for (limit in 1..source.length + 1) {
                    val result = limitReadingInput(source, limit)
                    check(result.text.startsWith(previous))
                    check(source.startsWith(result.text))
                    check(result.text.length <= limit)
                    val points = result.text.codePoints().toArray()
                    check(points.none { it in 0xD800..0xDFFF })
                    check(result.truncated == (source.length > limit))
                    previous = result.text
                    checks++
                }
                check(previous == source)
            }
            sources = sources.flatMap { prefix -> alphabet.map { prefix + it } }
        }
        check(checks > 4000)
    }
}
