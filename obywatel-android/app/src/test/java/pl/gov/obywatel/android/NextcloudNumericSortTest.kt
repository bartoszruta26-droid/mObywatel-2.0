// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class NextcloudNumericSortTest {
    private val rows = listOf(
        NextcloudTableRow(1, mapOf(1L to "10")),
        NextcloudTableRow(2, mapOf(1L to "2")),
        NextcloudTableRow(3, mapOf(1L to "-3")),
        NextcloudTableRow(4, mapOf(1L to "2,5")),
        NextcloudTableRow(5, emptyMap()),
        NextcloudTableRow(6, mapOf(1L to "brak")),
        NextcloudTableRow(7, mapOf(1L to "2.50")),
        NextcloudTableRow(8, mapOf(1L to ""))
    )

    @Test fun sortsNumbersAndKeepsMissingValuesLastInBothDirections() {
        assertEquals(listOf(3L, 2L, 4L, 7L, 1L, 5L, 6L, 8L),
            filterNextcloudTablePage(rows, "", 1L, false, numericSort = true).map { it.id })
        assertEquals(listOf(1L, 7L, 4L, 2L, 3L, 8L, 6L, 5L),
            filterNextcloudTablePage(rows, "", 1L, true, numericSort = true).map { it.id })
        assertEquals((1L..8L).toList(), rows.map { it.id })
    }

    @Test fun preservesTextSortAndServerOrderWhenRequested() {
        val page = rows.take(2)
        assertEquals(listOf(1L, 2L), filterNextcloudTablePage(page, "", 1L, false).map { it.id })
        assertEquals(listOf(2L, 1L), filterNextcloudTablePage(page, "", 1L, false, numericSort = true).map { it.id })
        assertSame(rows, filterNextcloudTablePage(rows, "", null, false, numericSort = true))
        assertTrue(filterNextcloudTablePage(emptyList(), "", 1L, false, numericSort = true).isEmpty())
    }

    @Test fun filtersBeforeNumericSorting() {
        assertEquals(listOf(2L, 4L, 7L),
            filterNextcloudTablePage(rows, "2", 1L, false, numericSort = true).map { it.id })
    }
}
