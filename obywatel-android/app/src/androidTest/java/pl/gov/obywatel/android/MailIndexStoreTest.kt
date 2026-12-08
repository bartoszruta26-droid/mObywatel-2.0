// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class MailIndexStoreTest {
    @Test fun draftRestoresChunkedAttachmentsAndReplacementRemovesOldBytes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val account = MailAccountConfig(address = UUID.randomUUID().toString() + "@example.org", imapHost = "imap.example.org").validated()
        val payload = ByteArray(300_000) { (it % 251).toByte() }
        val draft = MailDraft(to = "test@example.org", subject = "Test", text = "Treść",
            attachments = listOf(OutgoingMailAttachment("file.bin", payload, "application/pdf")),
            bcc = "hidden@example.org", receipts = MailReceiptOptions(true, true))
        try {
            MailDraftStore.save(context, account, draft)
            assertTrue(MailDraftStore.load(context, account).single().attachments.isEmpty())
            val opened = MailDraftStore.open(context, account, draft.id)
            assertArrayEquals(payload, opened.attachments.single().bytes)
            assertEquals("file.bin", opened.attachments.single().name)
            assertEquals("application/pdf", opened.attachments.single().mimeType)
            assertEquals(draft.bcc, opened.bcc)
            assertEquals(draft.receipts, opened.receipts)
            MailDraftStore.save(context, account, draft.copy(attachments = emptyList()))
            assertTrue(MailDraftStore.open(context, account, draft.id).attachments.isEmpty())
            val other = account.copy(address = "other@example.org")
            assertTrue(runCatching { MailDraftStore.open(context, other, draft.id) }.isFailure)
        } finally { MailDraftStore.remove(context, account, draft.id) }
        assertTrue(MailDraftStore.load(context, account).isEmpty())
    }

    @Test fun recordsAreIsolatedAndUpdatesDoNotRemoveOtherAccounts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val rows = mapOf("meta" to mapOf("account" to first), "h:1" to mapOf("subject" to "test subject"))
        MailIndexStore.save(context, first, rows)
        assertEquals(rows, MailIndexStore.load(context, first))
        assertNull(MailIndexStore.readRecord(context, second, "h:1"))
        MailIndexStore.putRecord(context, second, "h:1", mapOf("text" to "different account"))
        assertEquals("different account", MailIndexStore.readRecord(context, second, "h:1")?.get("text"))
        MailIndexStore.save(context, first, mapOf("meta" to mapOf("account" to first)))
        assertNull(MailIndexStore.readRecord(context, first, "h:1"))
        assertEquals("different account", MailIndexStore.readRecord(context, second, "h:1")?.get("text"))
    }
}
