// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailFolderCountsOrderTest {
    @Test fun preservesFolderOrderAndSeparatesReadAndUnread() {
        val template = MailHeader("Archiwum", 1, 1, "A", "a", "b", 0, false)
        val rows = listOf(template, template.copy(uid = 2, folder = "INBOX", seen = true),
            template.copy(uid = 3, seen = true), template.copy(uid = 4, folder = "INBOX"),
            template.copy(uid = 5, folder = "inbox", seen = true))
        val result = mailFolderCounts(rows)
        assertEquals(listOf("Archiwum", "INBOX", "inbox"), result.keys.toList())
        assertEquals(MailFolderCounts(2, 1), result["Archiwum"])
        assertEquals(MailFolderCounts(2, 1), result["INBOX"])
        assertEquals(MailFolderCounts(1, 0), result["inbox"])
        assertEquals(emptyMap<String, MailFolderCounts>(), mailFolderCounts(emptyList()))
        assertEquals(result, mailFolderCounts(rows))
        assertEquals(listOf(false, true, true, false, true), rows.map { it.seen })
    }

    @Test fun countsLargeFolderWithoutChangingInput() {
        val template = MailHeader("INBOX", 1, 1, "A", "a", "b", 0, false)
        val rows = List(10000) { template.copy(uid = it.toLong(), seen = it % 2 == 0) }
        assertEquals(mapOf("INBOX" to MailFolderCounts(10000, 5000)), mailFolderCounts(rows))
        assertEquals(10000, rows.size)
    }
}
