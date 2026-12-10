// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailInboxFilterTest {
    private val inboxUnread = MailHeader("INBOX", 1, 1, "Raport", "Anna <anna@example.org>", "me@example.org", 3, false)
    private val inboxRead = inboxUnread.copy(uid = 2, date = 2, seen = true)
    private val archiveUnread = inboxUnread.copy(folder = "Archive", uid = 3, date = 1, sender = "Jan <jan@example.org>")
    private val headers = listOf(inboxUnread, inboxRead, archiveUnread)

    @Test fun unreadFilterCombinesFolderSearchAndContactWithoutChangingOrder() {
        assertEquals(listOf(inboxUnread), filterMailHeaders(headers, "INBOX", "RAPORT", false, null, true))
        assertEquals(listOf(inboxUnread, archiveUnread), filterMailHeaders(headers, "INBOX", "", true, null, true))
        assertEquals(listOf(inboxUnread), filterMailHeaders(headers, "INBOX", "", true, "anna@example.org", true))
        assertEquals(listOf(inboxUnread, inboxRead), filterMailHeaders(headers, "INBOX", "", false, null, false))
        assertTrue(filterMailHeaders(headers, "INBOX", "nieistniejący", true, null, true).isEmpty())
    }

    @Test fun countsAreLocalAndUpdateWhenSeenFlagChanges() {
        val counts = mailFolderCounts(headers)
        assertEquals(MailFolderCounts(2, 1), counts["INBOX"])
        assertEquals(MailFolderCounts(1, 1), counts["Archive"])
        assertNull(counts["Empty"])
        val updated = headers.map { if (it.key == inboxUnread.key) it.copy(seen = true) else it }
        assertEquals(MailFolderCounts(2, 0), mailFolderCounts(updated)["INBOX"])
        assertTrue(filterMailHeaders(updated, "INBOX", "", false, null, true).isEmpty())
        assertEquals(3, headers.size)
    }

    @Test fun polishSearchCombinesTermsWithoutChangingStoredHeaders() {
        val accented = inboxUnread.copy(subject = "Zażółć gęślą jaźń",
            sender = "Łukasz <test@example.org>", cc = "Żaneta")
        val read = accented.copy(uid = 2, seen = true)
        val archive = accented.copy(uid = 3, folder = "Archive")
        val source = listOf(accented, read, archive)
        assertTrue(accented.matches("zazolc GESLA JAZN"))
        assertTrue(accented.matches("lukasz zaneta"))
        assertTrue(accented.matches("ZAŻÓŁĆ ŁUKASZ"))
        assertTrue(accented.matches("test@example.org"))
        assertFalse(accented.matches("zazolc nieobecny"))
        assertEquals(listOf(accented), filterMailHeaders(source, "INBOX", "zazolc lukasz", false, null, true))
        assertEquals(listOf(accented, archive), filterMailHeaders(source, "INBOX", "zazolc lukasz", true, null, true))
        assertEquals(listOf(accented, read), filterMailHeaders(source, "INBOX", " \t\n ", false, null, false))
        assertEquals(listOf(accented), filterMailHeaders(source, "INBOX", "zazolc", false, "test@example.org", true))
        assertEquals("Zażółć gęślą jaźń", accented.subject)
        assertEquals(listOf(accented, read, archive), source)
    }

}
