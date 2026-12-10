// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class MailOutboxPayloadStoreTest {
    @Test fun encryptedSnapshotIsIdempotentAndCannotBeReplaced() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val account = MailAccountConfig(address = UUID.randomUUID().toString() + "@example.org",
            imapHost = "imap.example.org", smtpHost = "smtp.example.org").validated()
        val bytes = ByteArray(300000) { (it % 251).toByte() }
        val draft = MailDraft(to = "a@example.org", text = "Treść",
            attachments = listOf(OutgoingMailAttachment("a.bin", bytes)))
        val payload = MailOutboxPayload.capture(draft)
        val namespace = "outbox-payload:" + account.cacheIdentity() + ":" + draft.id
        try {
            assertNull(MailOutboxPayloadStore.read(context, account, draft.id))
            MailOutboxPayloadStore.saveNew(context, account, payload)
            bytes[0] = 100
            MailOutboxPayloadStore.saveNew(context, account, payload)
            val restored = requireNotNull(MailOutboxPayloadStore.read(context, account, draft.id))
            assertEquals(payload.fingerprint, restored.fingerprint)
            assertEquals(0.toByte(), restored.toDraft().attachments.single().bytes[0])
            assertTrue(runCatching {
                MailOutboxPayloadStore.saveNew(context, account,
                    MailOutboxPayload.capture(draft.copy(text = "Inna treść")))
            }.isFailure)
            assertEquals(payload.fingerprint,
                MailOutboxPayloadStore.read(context, account, draft.id)?.fingerprint)
            assertNull(MailOutboxPayloadStore.read(context, account.copy(address = "other@example.org"), draft.id))
            MailIndexStore.putRecord(context, namespace, "chunk:0:0", mapOf("type" to "chunk", "data" to "AAAA"))
            assertTrue(runCatching { MailOutboxPayloadStore.read(context, account, draft.id) }.isFailure)
        } finally {
            MailIndexStore.save(context, namespace, mapOf("meta" to mapOf("account" to namespace)))
        }
    }
}
