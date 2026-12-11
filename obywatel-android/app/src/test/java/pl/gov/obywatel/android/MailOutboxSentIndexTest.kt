// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class MailOutboxSentIndexTest {
    private val id = "40e93b71-a213-4b9d-9f4b-8b9011c9a9e3"
    private val expected = mailOutboxMessageId(id)
    private fun header(folder: String, value: String = expected) = MailHeader(folder, 1, 1,
        "subject", "sender", "recipient", 1, true, messageId = value)
    private fun sent(path: String = "Sent", synced: Long = 1) = MailFolderEntry(path, path, "sent", synced)

    @Test fun requiresSyncedSentFolderAndExactId() {
        fun evidence(folders: List<MailFolderEntry>, headers: List<MailHeader>) =
            MailOutboxSentIndex.from(MailSnapshot(folders, headers)).evidence(id)
        check(evidence(emptyList(), emptyList()) == MailOutboxSentEvidence.NO_SYNCED_SENT)
        check(evidence(listOf(sent(synced = 0)), listOf(header("Sent"))) == MailOutboxSentEvidence.NO_SYNCED_SENT)
        check(evidence(listOf(MailFolderEntry("INBOX", "INBOX", "inbox", 1)), listOf(header("INBOX"))) == MailOutboxSentEvidence.NO_SYNCED_SENT)
        check(evidence(listOf(sent()), emptyList()) == MailOutboxSentEvidence.NOT_FOUND)
        check(evidence(listOf(sent()), listOf(header("INBOX"))) == MailOutboxSentEvidence.NOT_FOUND)
        check(evidence(listOf(sent()), listOf(header("Sent", "prefix$expected"))) == MailOutboxSentEvidence.NOT_FOUND)
        check(evidence(listOf(sent()), listOf(header("Sent", expected.uppercase()))) == MailOutboxSentEvidence.NOT_FOUND)
        check(evidence(listOf(sent()), listOf(header("Sent"))) == MailOutboxSentEvidence.FOUND)
    }

    @Test fun multipleFoldersAndDuplicateHeadersRemainOnlyLocalEvidence() {
        val index = MailOutboxSentIndex.from(MailSnapshot(listOf(sent("Sent1", 0), sent("Sent2", 4)),
            listOf(header("Sent1"), header("Sent2"), header("Sent2"))))
        check(index.evidence(id) == MailOutboxSentEvidence.FOUND)
        check(index.evidence("40e93b71-a213-4b9d-9f4b-8b9011c9a9e4") == MailOutboxSentEvidence.NOT_FOUND)
        val staleOnly = MailOutboxSentIndex.from(MailSnapshot(listOf(sent("Sent1", 0), sent("Sent2", 4)),
            listOf(header("Sent1"))))
        check(staleOnly.evidence(id) == MailOutboxSentEvidence.NOT_FOUND)
    }
}
