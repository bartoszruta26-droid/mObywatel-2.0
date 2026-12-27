// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class LocalMaterialModeTest {
    @Test fun fragmentsPreserveTextAndUnicode() {
        val text = "a".repeat(1599) + "📚" + "Łódź ".repeat(600)
        val parts = materialFragments(text)
        assertEquals(text, parts.joinToString(""))
        assertTrue(parts.all { it.length in 1..1600 && !it.last().isHighSurrogate() && !it.first().isLowSurrogate() })
        assertTrue(materialFragments("").isEmpty())
    }

    @Test fun eachModeFitsTheLocalBudget() {
        val input = "ż".repeat(1600)
        for (mode in LocalMaterialMode.entries) {
            assertNull(mode.prompt("  "))
            assertNull(mode.prompt("x".repeat(2001)))
            val prompt = requireNotNull(mode.prompt(input))
            assertTrue(prompt.endsWith(input))
            assertTrue(prompt.length <= 2000)
        }
    }

    @Test fun resumeSkipsBlankPartsAndStopsAtEnd() {
        val parts = listOf(" ", "pierwszy", "\n", "drugi", "\t")
        assertEquals(1, nextMaterialIndex(parts, 0))
        assertEquals(3, nextMaterialIndex(parts, 2))
        assertEquals(3, nextMaterialIndex(parts, 3))
        assertEquals(parts.size, nextMaterialIndex(parts, 4))
        assertEquals(parts.size, nextMaterialIndex(parts, parts.size))
        assertEquals(0, nextMaterialIndex(emptyList(), 0))
    }

    @Test fun invalidResumePositionIsRejected() {
        assertTrue(runCatching { nextMaterialIndex(listOf("a"), -1) }.isFailure)
        assertTrue(runCatching { nextMaterialIndex(listOf("a"), 2) }.isFailure)
    }

    @Test fun exportPreservesNumbersAndMarksPartialSeries() {
        val document = materialDocument(listOf(0 to "Łódź", 2 to "Treść 📚"), false)
        assertTrue(document.startsWith("Niepełny"))
        assertTrue(document.endsWith("Fragment 1\nŁódź\n\nFragment 3\nTreść 📚"))
        assertFalse(materialDocument(listOf(0 to "Całość"), true).startsWith("Niepełny"))
        assertTrue(runCatching { materialDocument(listOf(1 to "a", 1 to "b"), true) }.isFailure)
    }

    @Test fun ocrChecksOrderDecimalsAndMissingNumbers() {
        assertFalse(ocrNumbersChanged("Kwtoa 12,50 zł", "Kwota 12,50 zł"))
        assertTrue(ocrNumbersChanged("Kw0ta 12,50 zł", "Kwota 12,50 zł"))
        assertTrue(ocrNumbersChanged("12,50", "1250"))
        assertTrue(ocrNumbersChanged("1 i 2", "2 i 1"))
        assertTrue(ocrNumbersChanged("2026-12-27", "2026-12"))
    }

    @Test fun savedSeriesMatchesExactSourceAndModel() {
        val key = seriesKey(listOf("ab", "c"), "model")
        assertEquals(64, key.length)
        assertNotEquals(key, seriesKey(listOf("a", "bc"), "model"))
        assertNotEquals(key, seriesKey(listOf("ab", "c"), "other"))
    }

    @Test fun restorePreservesCompletedPrefixAndSkipsWhitespace() {
        val parts = listOf("A", " ", "B", "C")
        val record = mapOf("mode" to "OCR", "0" to "Łódź", "2" to "B")
        val (mode, rows) = restoredSeries(parts, record)
        assertEquals(LocalMaterialMode.OCR, mode)
        assertEquals(listOf(0 to "Łódź", 2 to "B"), rows)
        assertEquals(3, nextMaterialIndex(parts, rows.last().first + 1))
        assertTrue(runCatching { restoredSeries(parts, record - "0") }.isFailure)
        assertTrue(runCatching { restoredSeries(parts, record + ("2" to " ")) }.isFailure)
        assertTrue(runCatching { restoredSeries(parts, record + ("mode" to "UNKNOWN")) }.isFailure)
    }
}
