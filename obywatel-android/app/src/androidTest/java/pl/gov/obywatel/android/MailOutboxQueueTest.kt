// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class MailOutboxQueueTest {
    @Test fun persistedApprovedCopyIsClaimedOnceAndNeverSilentlyReplaced() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val account = MailAccountConfig(address = UUID.randomUUID().toString() + "@example.org",
            imapHost = "imap.example.org", smtpHost = "smtp.example.org").validated()
        val draft = MailDraft(to = "a@example.org", text = "Pierwsza treść",
            attachments = listOf(OutgoingMailAttachment("a.bin", byteArrayOf(1, 2, 3))))
        val ledger = "outbox:" + account.cacheIdentity()
        val payload = "outbox-payload:" + account.cacheIdentity() + ":" + draft.id
        try {
            val queued = MailOutboxQueue.enqueue(context, account, draft)
            assertEquals(MailOutboxState.QUEUED, queued.state)
            assertEquals(MailOutboxPayload.capture(draft).fingerprint, queued.payloadFingerprint)
            assertEquals(queued, MailOutboxQueue.enqueue(context, account, draft))
            assertTrue(runCatching {
                MailOutboxQueue.enqueue(context, account, draft.copy(text = "Inna treść"))
            }.isFailure)
            assertNull(MailOutboxQueue.claim(context, account.copy(smtpHost = "other.example.org"), draft.id, 0))
            assertNull(MailOutboxQueue.claim(context, account, draft.id, 1))
            val claimed = requireNotNull(MailOutboxQueue.claim(context, account, draft.id, 0))
            assertEquals(MailOutboxState.IN_FLIGHT, claimed.record.state)
            assertEquals(queued.payloadFingerprint, claimed.payload.fingerprint)
            assertEquals("Pierwsza treść", claimed.payload.toDraft().text)
            assertArrayEquals(byteArrayOf(1, 2, 3), claimed.payload.toDraft().attachments.single().bytes)
            assertNull(MailOutboxQueue.claim(context, account, draft.id, 0))
            assertNull(MailOutboxQueue.claim(context, account, draft.id, 1))
            assertEquals(claimed.record, MailOutboxLedger.read(context, account, draft.id))
        } finally {
            MailIndexStore.save(context, ledger, mapOf("meta" to mapOf("account" to ledger)))
            MailIndexStore.save(context, payload, mapOf("meta" to mapOf("account" to payload)))
        }
    }

    @Test fun missingPayloadDoesNotAdvanceTheDurableRecord() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val account = MailAccountConfig(address = UUID.randomUUID().toString() + "@example.org",
            imapHost = "imap.example.org", smtpHost = "smtp.example.org").validated()
        val draft = MailDraft(to = "a@example.org", text = "Treść")
        val ledger = "outbox:" + account.cacheIdentity()
        val payload = "outbox-payload:" + account.cacheIdentity() + ":" + draft.id
        try {
            val queued = MailOutboxQueue.enqueue(context, account, draft)
            MailIndexStore.save(context, payload, mapOf("meta" to mapOf("account" to payload)))
            assertTrue(runCatching { MailOutboxQueue.claim(context, account, draft.id, 0) }.isFailure)
            assertEquals(queued, MailOutboxLedger.read(context, account, draft.id))
        } finally {
            MailIndexStore.save(context, ledger, mapOf("meta" to mapOf("account" to ledger)))
            MailIndexStore.save(context, payload, mapOf("meta" to mapOf("account" to payload)))
        }
    }
}
