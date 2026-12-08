// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import ezvcard.VCardVersion
import org.junit.Assert.*
import org.junit.Test

class MailContactsPolicyTest {
    @Test fun editingPreservesOtherVCardPropertiesAndRemoteIdentity() {
        val raw = "BEGIN:VCARD\r\nVERSION:4.0\r\nFN:Anna\r\nEMAIL:a@example.org\r\nTEL:123456789\r\nUID:urn:uuid:123\r\nEND:VCARD\r\n"
        val original = MailContactCodec.parse(raw, "carddav:test").single().copy(href = "https://example.org/book/a.vcf", etag = "\"v1\"")
        val edited = MailContactCodec.edit(original, "Anna Nowak", "a@example.org,b@example.org", "Praca")
        assertEquals(original.id, edited.id)
        assertEquals(original.href, edited.href)
        assertEquals(original.etag, edited.etag)
        assertEquals("Anna Nowak", edited.name)
        assertEquals(listOf("a@example.org", "b@example.org"), edited.emails)
        assertEquals(listOf("Praca"), edited.groups)
        val card = ezvcard.Ezvcard.parse(edited.vcard).first()
        assertTrue(card.telephoneNumbers.isNotEmpty())
        assertEquals("urn:uuid:123", card.uid.value)
    }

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

    @Test fun cardDavDeltaRecognizesChangedAndDeletedResources() {
        val report = parseCardDavSyncReport("""<d:multistatus xmlns:d="DAV:">
            <d:response><d:href>/book/a.vcf</d:href><d:propstat><d:prop><d:getetag>"v2"</d:getetag></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>
            <d:response><d:href>/book/b.vcf</d:href><d:status>HTTP/1.1 404 Not Found</d:status></d:response>
            <d:sync-token>urn:sync:2</d:sync-token></d:multistatus>""")
        assertEquals("urn:sync:2", report.token)
        assertEquals(listOf(MailCardDavChange("/book/a.vcf", false, "\"v2\""), MailCardDavChange("/book/b.vcf", true)), report.changes)
    }

    @Test fun cardDavDeltaRejectsTruncatedReportsAndMissingTokens() {
        val truncated = """<d:multistatus xmlns:d="DAV:"><d:response><d:href>/book/</d:href><d:status>HTTP/1.1 507 Insufficient Storage</d:status></d:response><d:sync-token>new</d:sync-token></d:multistatus>"""
        assertTrue(runCatching { parseCardDavSyncReport(truncated) }.isFailure)
        assertTrue(runCatching { parseCardDavSyncReport("""<d:multistatus xmlns:d="DAV:"/>""") }.isFailure)
        assertTrue(parseCardDavSyncReport("""<d:multistatus xmlns:d="DAV:"><d:sync-token>new</d:sync-token></d:multistatus>""").changes.isEmpty())
    }

    @Test fun rejectsDoctypeInCardDav() {
        assertTrue(runCatching { parseCardDavResponses("<!DOCTYPE x><x/>") }.isFailure)
    }
}
