// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.text.Normalizer
import org.junit.Assert.*
import org.junit.Test

class NextcloudUnicodeSearchTest {
    private fun nfd(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
    private val rows = listOf(
        NextcloudTableRow(1, mapOf(1L to nfd("Żółć"), 2L to "Łódź", 3L to "10")),
        NextcloudTableRow(2, mapOf(1L to "Żółć", 2L to nfd("Łódź"), 3L to "2")),
        NextcloudTableRow(3, mapOf(1L to "Żółć", 2L to "Gdańsk", 3L to "1")),
        NextcloudTableRow(4, emptyMap())
    )

    @Test fun findsCanonicalUnicodeEquivalentsAcrossCells() {
        for (first in listOf("zolc", "Żółć", nfd("Żółć"), "ZOLC")) {
            for (second in listOf("lodz", "Łódź", nfd("Łódź"), "LODZ")) {
                assertEquals(listOf(1L, 2L), filterNextcloudTablePage(rows, "$first $second", null, false).map { it.id })
            }
        }
        assertEquals(nfd("Żółć"), rows.first().cells[1L])
    }

    @Test fun treatsUnicodeSeparatorsAsWordBoundaries() {
        for (separator in listOf("\u00a0", "\u202f", "\u2003", "\u3000", "\t", "\n")) {
            assertEquals(listOf(1L, 2L), filterNextcloudTablePage(rows, "zolc" + separator + "lodz", null, false).map { it.id })
        }
        assertSame(rows, filterNextcloudTablePage(rows, "\u00a0\u202f", null, false))
    }

    @Test fun preservesNumericSortingAndRejectsAbsentTerms() {
        assertEquals(listOf(2L, 1L), filterNextcloudTablePage(rows, "zolc\u00a0lodz", 3L, false, numericSort = true).map { it.id })
        assertEquals(listOf(1L, 2L), filterNextcloudTablePage(rows, "zolc\u00a0lodz", 3L, true, numericSort = true).map { it.id })
        assertTrue(filterNextcloudTablePage(rows, "zolc\u00a0nieobecny", null, false).isEmpty())
    }
}
