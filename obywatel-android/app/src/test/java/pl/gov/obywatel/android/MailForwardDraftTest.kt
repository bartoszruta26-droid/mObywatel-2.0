// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailForwardDraftTest {
    private val header = MailHeader("INBOX", 1, 1, "Raport", "Anna", "", 0, true)
    private val prefix = "\n\n--- Przekazana wiadomość ---\nOd: Anna\nTemat: Raport\n\n"
    private val limit = 128 * 1024
    private val marker = "\n[Podgląd skrócony]"

    @Test fun preservesWarningForBothServerAndDraftTruncation() {
        for (truncated in listOf(true, false)) {
            val draft = mailForwardDraft(header, MailBody("x".repeat(limit), truncated))
            assertTrue(draft.text.endsWith(marker))
            assertTrue(draft.text.length <= limit)
        }
    }

    @Test fun shortMessagesPreserveTextAndSubject() {
        val draft = mailForwardDraft(header, MailBody("tekst", false))
        assertEquals(prefix + "tekst", draft.text)
        assertEquals("Fwd: Raport", draft.subject)
        assertEquals(prefix + "tekst" + marker, mailForwardDraft(header, MailBody("tekst", true)).text)
        assertEquals("FWD: Raport", mailForwardDraft(header.copy(subject = "FWD: Raport"), MailBody("", false)).subject)
    }

    @Test fun neverSplitsUtf16PairWhenReservingWarningSpace() {
        val body = "x".repeat(limit - marker.length - prefix.length - 1) + "\uD83E\uDD8A" + "y".repeat(30)
        val draft = mailForwardDraft(header, MailBody(body, false))
        assertTrue(draft.text.endsWith(marker))
        assertEquals('x', draft.text.removeSuffix(marker).last())
    }
}
