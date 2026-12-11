// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class MailOutboxMessageIdTest {
    private val id = "40e93b71-a213-4b9d-9f4b-8b9011c9a9e3"

    @Test fun stableIdentifierUsesOnlyCanonicalDraftId() {
        val expected = "<40e93b71-a213-4b9d-9f4b-8b9011c9a9e3@outbox.invalid>"
        check(mailOutboxMessageId(id) == expected)
        check(mailOutboxMessageId(id) == mailOutboxMessageId(id))
        check(mailOutboxMessageId("40e93b71-a213-4b9d-9f4b-8b9011c9a9e4") != expected)
        for (invalid in listOf("", "1-1-1-1-1", id.uppercase(), "$id\r\nX-Test: injected", "$id@example.org")) {
            check(runCatching { mailOutboxMessageId(invalid) }.isFailure)
        }
    }

    @Test fun onlyExactMessageIdInSentFolderIsEvidence() {
        val expected = mailOutboxMessageId(id)
        check(mailOutboxSentMatch(expected, expected, "sent"))
        check(!mailOutboxSentMatch(expected, expected, "inbox"))
        check(!mailOutboxSentMatch(expected, expected, "drafts"))
        check(!mailOutboxSentMatch(expected, "prefix$expected", "sent"))
        check(!mailOutboxSentMatch(expected, expected.uppercase(), "sent"))
        check(!mailOutboxSentMatch(expected, "", "sent"))
        check(!mailOutboxSentMatch(expected, "$expected $expected", "sent"))
    }
}
