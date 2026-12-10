// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TtsPeriodScanTest {
    private fun normalizeIdentity(text: String) = TtsTextNormalizationResult(
        text, text.length,
        listOf(TtsTextSourceMapping(0, text.length, 0, text.length, true)),
        TtsProsodyPlan.empty(text.length, text.length)
    )

    @Test fun abbreviationsAndDecimalPeriodsRetainBoundaries() {
        val text = "DR. Kowalski. Wynik 3.14. Koniec."
        val segments = TtsProsodyAnalyzer.analyze(normalizeIdentity(text)).segments
        assertEquals(listOf("DR. Kowalski.", "Wynik 3.14.", "Koniec."), segments.map { it.text })
        segments.forEach { segment ->
            assertEquals(segment.text, text.substring(segment.outputStartUtf16, segment.outputEndUtf16))
        }
    }

    @Test fun longRepeatedSentencesRetainOffsets() {
        val text = "Zdanie. ".repeat(1000).trimEnd()
        val segments = TtsProsodyAnalyzer.analyze(normalizeIdentity(text)).segments
        assertEquals(1000, segments.size)
        segments.forEachIndexed { index, segment ->
            assertEquals(index * 8, segment.outputStartUtf16)
            assertEquals(index * 8 + 7, segment.outputEndUtf16)
            assertEquals("Zdanie.", segment.text)
        }
    }
}
