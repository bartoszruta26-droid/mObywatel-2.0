// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailInboxUnknownDateTest {
    @Test fun invalidDatesPreserveSourceOrderWithinEachGroup() {
        val template = MailHeader("INBOX", 1, 1, "A", "a", "b", 0, false)
        val rows = listOf(template, template.copy(uid = 2, date = 20, seen = true),
            template.copy(uid = 3, date = -1), template.copy(uid = 4, date = 10),
            template.copy(uid = 5, date = -9, seen = true), template.copy(uid = 6, seen = true),
            template.copy(uid = 7, date = 20))
        assertEquals(listOf(4L, 2L, 7L, 1L, 3L, 5L, 6L),
            orderMailHeaders(rows, MailInboxOrder.OLDEST).map { it.uid })
        assertEquals(listOf(7L, 4L, 1L, 3L, 2L, 5L, 6L),
            orderMailHeaders(rows, MailInboxOrder.UNREAD_FIRST).map { it.uid })
        assertSame(rows, orderMailHeaders(rows, MailInboxOrder.NEWEST))
        assertEquals((1L..7L).toList(), rows.map { it.uid })
    }
}
