// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailUnfilteredViewTest {
    @Test fun unfilteredAllFoldersReusesListButActiveFiltersStillApply() {
        val a = MailHeader("INBOX", 1, 1, "A", "a", "b", 0, false)
        val b = a.copy(uid = 2, folder = "Archive", subject = "Archiwalny temat", seen = true)
        val rows = listOf(a, b)
        assertSame(rows, filterMailHeaders(rows, null, " \t\n ", true, null, false))
        assertEquals(listOf(a), filterMailHeaders(rows, "INBOX", "", false, null, false))
        assertEquals(listOf(a), filterMailHeaders(rows, null, "", true, null, true))
        assertEquals(listOf(b), filterMailHeaders(rows, null, "Archiwalny", true, null, false))
        assertTrue(filterMailHeaders(rows, null, "", false, null, false).isEmpty())
        assertEquals(listOf(a, b), rows)
    }
}
