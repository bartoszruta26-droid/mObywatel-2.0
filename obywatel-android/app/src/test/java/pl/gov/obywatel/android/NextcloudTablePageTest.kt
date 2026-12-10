// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class NextcloudTablePageTest {
    private val rows = listOf(
        NextcloudTableRow(3, mapOf(1L to "Beta", 2L to "Warszawa")),
        NextcloudTableRow(2, mapOf(1L to "alfa", 2L to "Gostynin")),
        NextcloudTableRow(1, mapOf(1L to "Alfa", 2L to "GOSTYNIN"))
    )
    @Test fun caseInsensitiveSearchAcrossAllCells() {
        assertEquals(listOf(2L, 1L), filterNextcloudTablePage(rows, " gostynin ", null, false).map { it.id })
        assertTrue(filterNextcloudTablePage(rows, "Nieobecne", null, false).isEmpty())
    }
    @Test fun searchMatchesPolishLettersWithOrWithoutDiacritics() {
        val page = listOf(
            NextcloudTableRow(3, mapOf(1L to "Żółć", 2L to "Łódź")),
            NextcloudTableRow(2, mapOf(1L to "ZOLC", 2L to "Lodz")),
            NextcloudTableRow(1, mapOf(1L to "Alfa", 2L to "GOSTYNIN"))
        )
        assertEquals(listOf(3L, 2L), filterNextcloudTablePage(page, " zolc ", null, false).map { it.id })
        assertEquals(listOf(3L, 2L), filterNextcloudTablePage(page, "ŁÓDŹ", null, false).map { it.id })
        assertTrue(filterNextcloudTablePage(page, "nieobecne", null, false).isEmpty())
        assertSame(page, filterNextcloudTablePage(page, "  ", null, false))
        assertEquals(listOf(1L), filterNextcloudTablePage(page, "gostynin", null, false).map { it.id })
        assertEquals(listOf(1L, 2L, 3L), filterNextcloudTablePage(page, "", 1L, false).map { it.id })
        assertEquals("Żółć", page.first().cells[1L])
    }

    @Test fun matchesEveryWordAcrossDifferentCellsInAnyOrder() {
        val page = listOf(
            NextcloudTableRow(1, mapOf(1L to "Żółć", 2L to "Łódź")),
            NextcloudTableRow(2, mapOf(1L to "Łódź Żółć")),
            NextcloudTableRow(3, mapOf(1L to "Żółć", 2L to "Gdańsk")),
            NextcloudTableRow(4, emptyMap())
        )
        assertEquals(listOf(1L, 2L), filterNextcloudTablePage(page, "zolc lodz", null, false).map { it.id })
        assertEquals(listOf(1L, 2L), filterNextcloudTablePage(page, "  ŁÓDŹ\tżółć\n", null, false).map { it.id })
        assertTrue(filterNextcloudTablePage(page, "zolc nieobecny", null, false).isEmpty())
        assertSame(page, filterNextcloudTablePage(page, "", null, false))
        assertEquals(listOf(3L), filterNextcloudTablePage(page, "gdańsk", null, false).map { it.id })
        assertEquals("Żółć", page.first().cells[1L])
    }

    @Test fun sortDoesNotChangeSourceOrderOrServerPageSize() {
        assertEquals(listOf(1L, 2L, 3L), filterNextcloudTablePage(rows, "", 1L, false).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), filterNextcloudTablePage(rows, "", 1L, true).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), rows.map { it.id })
    }
}
