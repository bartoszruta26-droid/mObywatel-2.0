// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import ezvcard.VCardVersion
import org.junit.Assert.*
import org.junit.Test

class MailContactsPolicyTest {
    @Test fun vcardVersionsPreserveNamesAndEmail() {
        val source = MailContactCodec.create("Żaneta Kowalska", "zaneta@example.org", listOf("Praca"))
        for (version in listOf(VCardVersion.V2_1, VCardVersion.V3_0, VCardVersion.V4_0)) {
            val parsed = MailContactCodec.parse(MailContactCodec.export(listOf(source), version)).single()
            assertEquals(source.name, parsed.name)
            assertEquals(source.emails, parsed.emails)
        }
    }

    @Test fun vcardMultipleContactsAndAddresses() {
        val raw = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Anna\r\nN:Anna;;;;\r\nEMAIL:a@example.org\r\nEMAIL:b@example.org\r\nEND:VCARD\r\n" +
            "BEGIN:VCARD\r\nVERSION:4.0\r\nFN:Jan\r\nEMAIL:c@example.org\r\nEND:VCARD\r\n"
        val contacts = MailContactCodec.parse(raw)
        assertEquals(2, contacts.size)
        assertEquals(listOf("a@example.org", "b@example.org"), contacts.first().emails)
        assertEquals(listOf("a@example.org", "b@example.org"), mailRecipientSuggestions(contacts, "Anna"))
        assertEquals("a@example.org, b@example.org", mailApplySuggestion("a@example.org, Ann", "b@example.org"))
    }

    @Test fun duplicatesAndExactDomainFilters() {
        val first = MailContactCodec.create("A", "A@example.org")
        val second = MailContactCodec.create("B", "a@example.org")
        assertEquals(1, MailContactCodec.duplicatePairs(listOf(first, second)).size)
        assertTrue(mailNotificationMatches("Anna <anna@example.org>", "@example.org"))
        assertFalse(mailNotificationMatches("Anna <anna@notexample.org>", "@example.org"))
        assertFalse(mailNotificationMatches("Anna <anna@example.org.evil.test>", "@example.org"))
        assertTrue(mailNotificationMatches("Anna <anna@example.org>", "anna@example.org"))
        assertFalse(mailNotificationMatches("Anna <anna@example.org>", ""))
    }

    @Test fun replyAllExcludesOwnAddressAndDeduplicates() {
        val message = MailHeader("INBOX", 1, 2, "Temat", "Anna <anna@example.org>", "me@example.org, jan@example.org",
            0, false, messageId = "<id@example.org>", cc = "jan@example.org, biuro@example.org")
        val draft = mailReplyDraft(message, "me@example.org", true)
        assertEquals("anna@example.org", draft.to)
        assertEquals("jan@example.org, biuro@example.org", draft.cc)
        assertTrue(draft.bcc.isEmpty())
        assertEquals("<id@example.org>", draft.replyToMessageId)
        assertTrue(mailHeaderHasAddress(message, "biuro@example.org"))
        assertFalse(mailHeaderHasAddress(message, "uro@example.org"))
    }

    @Test fun rejectsDoctypeInCardDav() {
        assertTrue(runCatching { parseCardDavResponses("<!DOCTYPE x><x/>") }.isFailure)
    }
}
