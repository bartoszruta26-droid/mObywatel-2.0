// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailInboxSortTest {
    private val a = MailHeader("INBOX", 1, 1, "A", "a", "b", 30, true)
    private val b = a.copy(uid = 2, date = 20, seen = false)
    private val c = a.copy(uid = 3, date = 10, seen = false)
    private val d = a.copy(uid = 4, date = 0)
    private val e = a.copy(uid = 5, date = 20, seen = false)
    private val source = listOf(a, b, e, c, d)

    @Test fun oldestFirstKeepsUnknownDatesLastAndTiesStable() {
        assertEquals(listOf(c, b, e, a, d), orderMailHeaders(source, MailInboxOrder.OLDEST))
        assertEquals(listOf(a, b, e, c, d), source)
    }

    @Test fun unreadFirstKeepsNewestWithinEachGroup() {
        assertEquals(listOf(b, e, c, a, d), orderMailHeaders(source, MailInboxOrder.UNREAD_FIRST))
        assertEquals(listOf(a, b, e, c, d), source)
    }

    @Test fun newestReusesExistingRepositoryOrderAndHandlesEmptyLists() {
        assertSame(source, orderMailHeaders(source, MailInboxOrder.NEWEST))
        assertTrue(orderMailHeaders(emptyList(), MailInboxOrder.OLDEST).isEmpty())
    }
}
