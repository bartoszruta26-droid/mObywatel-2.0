// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailNotificationDeltaTest {
    private fun row(uid: Long, validity: Long = 7, seen: Boolean = false,
        sender: String = "a@example.org", folder: String = "INBOX", pop: String = "") =
        MailHeader(folder, validity, uid, "", sender, "", 0, seen, pop)
    private fun snap(vararg rows: MailHeader, path: String = "INBOX", synced: Long = 10) =
        MailSnapshot(listOf(MailFolderEntry(path, path, "inbox", synced)), rows.toList())
    private fun count(before: MailSnapshot, after: MailSnapshot) =
        mailNewNotificationCount(before, after) { it == "a@example.org" }

    @Test fun onlyNewUnreadMatchingImapMessagesAreCounted() {
        val before = snap(row(10), row(12))
        val after = snap(row(8), row(10), row(12), row(13), row(14, seen = true),
            row(15, sender = "b@example.org"), row(16, folder = "Archive"))
        assertEquals(1, count(before, after))
    }

    @Test fun changedMailboxIdentityEstablishesANewBaseline() {
        val before = snap(row(10), row(12))
        assertEquals(0, count(before, snap(row(1, 8), row(2, 8))))
        assertEquals(0, count(before, snap(row(13, folder = "NewInbox"), path = "NewInbox")))
        assertEquals(0, count(snap(synced = 0), snap(row(1))))
        assertEquals(1, count(snap(), snap(row(1))))
        assertEquals(0, count(before, snap()))
        assertEquals(0, count(before, MailSnapshot()))
    }

    @Test fun popUidlRemainsStableAndProtocolChangesEstablishNewBaseline() {
        val before = snap(row(0, 0, pop = "p1"))
        assertEquals(1, count(before, snap(row(0, 0, pop = "p1"), row(0, 0, pop = "p2"))))
        assertEquals(0, count(before, snap(row(1))))
        assertEquals(0, count(snap(row(10)), snap(row(0, 0, pop = "p1"))))
    }
}
