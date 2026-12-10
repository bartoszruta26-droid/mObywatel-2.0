// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailReplyRecipientDedupTest {
    private val header = MailHeader("INBOX", 1, 2, "Raport", "sender@example.org",
        "ME@example.org, b@example.org, c@example.org", 0, false,
        messageId = "<id@example.org>", replyTo = "A@example.org, a@example.org, me@example.org, b@example.org",
        cc = "B@example.org, D@example.org, A@example.org")

    @Test fun replyAllDeduplicatesAcrossRecipientFieldsPreservingFirstOccurrence() {
        val draft = mailReplyDraft(header, "me@example.org", true)
        assertEquals("A@example.org, b@example.org", draft.to)
        assertEquals("c@example.org, D@example.org", draft.cc)
        assertEquals("Re: Raport", draft.subject)
        assertEquals("<id@example.org>", draft.replyToMessageId)
        assertEquals("", draft.bcc)
    }

    @Test fun replyToSenderDeduplicatesAndDoesNotIncludeOtherRecipients() {
        val draft = mailReplyDraft(header, "me@example.org", false)
        assertEquals("A@example.org, b@example.org", draft.to)
        assertEquals("", draft.cc)
    }

    @Test fun blankReplyToFallsBackToSenderWithoutAddingSubjectPrefixTwice() {
        val draft = mailReplyDraft(header.copy(replyTo = "", subject = "RE: Raport", messageId = ""), "me@example.org", false)
        assertEquals("sender@example.org", draft.to)
        assertEquals("RE: Raport", draft.subject)
        assertNull(draft.replyToMessageId)
    }
}
