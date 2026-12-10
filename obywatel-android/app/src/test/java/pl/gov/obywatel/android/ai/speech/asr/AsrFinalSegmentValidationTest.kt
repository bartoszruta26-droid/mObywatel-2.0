// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.asr

import org.junit.Assert.*
import org.junit.Test

class AsrFinalSegmentValidationTest {
    private fun word(start: Long, end: Long) = AsrWordSegment("słowo", start, end, null)

    private fun result(words: List<AsrWordSegment>) =
        AsrEvent.FinalResult("test-session", "tekst", words, 100, 200, null)

    @Test fun acceptsEmptyEqualStartsAndOverlappingWordsWithinResult() {
        assertTrue(result(emptyList()).segments.isEmpty())
        val words = listOf(word(100, 160), word(100, 150), word(140, 200))
        assertEquals(words, result(words).segments)
    }

    @Test fun rejectsDecreasingStartsAndOutOfRangeWords() {
        for (words in listOf(
            listOf(word(140, 160), word(130, 170)),
            listOf(word(99, 150)),
            listOf(word(100, 201))
        )) {
            assertTrue(runCatching { result(words) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun acceptsMaximumSegmentCountAndRejectsOneMore() {
        val maximum = AsrEvent.FinalResult.MAX_SEGMENTS
        val words = List(maximum) { word(100, 200) }
        assertEquals(maximum, result(words).segments.size)
        assertTrue(runCatching { result(words + word(100, 200)) }.exceptionOrNull() is IllegalArgumentException)
    }
}
