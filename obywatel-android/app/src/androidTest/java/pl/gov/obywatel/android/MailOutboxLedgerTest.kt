// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class MailOutboxLedgerTest {
    @Test fun encryptedRecordSurvivesReloadAndRejectsDuplicateClaims() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val account = MailAccountConfig(address = UUID.randomUUID().toString() + "@example.org",
            imapHost = "imap.example.org", smtpHost = "smtp.example.org").validated()
        val id = UUID.randomUUID().toString()
        val namespace = "outbox:" + account.cacheIdentity()
        try {
            val queued = MailOutboxLedger.register(context, account, id, "a".repeat(64))
            assertEquals(MailOutboxState.QUEUED, queued.state)
            assertEquals(queued, MailOutboxLedger.read(context, account, id))
            assertEquals("a".repeat(64), queued.payloadFingerprint)
            assertTrue(runCatching { MailOutboxLedger.register(context, account, id, "b".repeat(64)) }.isFailure)
            val claimed = requireNotNull(MailOutboxLedger.advance(context, account, id, 0, MailOutboxEvent.START))
            assertEquals(MailOutboxState.IN_FLIGHT, claimed.state)
            assertEquals(claimed, MailOutboxLedger.register(context, account, id, "a".repeat(64)))
            assertNull(MailOutboxLedger.advance(context, account, id, 0, MailOutboxEvent.START))
            val recovered = requireNotNull(MailOutboxLedger.advance(context, account, id, 1, MailOutboxEvent.RECOVER_INTERRUPTED))
            assertEquals(MailOutboxState.UNCERTAIN, recovered.state)
            assertEquals(listOf(recovered), MailOutboxLedger.list(context, account))
            assertNull(MailOutboxLedger.advance(context, account, id, 2, MailOutboxEvent.START))
            assertNull(MailOutboxLedger.read(context, account.copy(address = "other@example.org"), id))
        } finally {
            MailIndexStore.save(context, namespace, mapOf("meta" to mapOf("account" to namespace)))
        }
    }

    @Test fun changedSmtpEndpointDoesNotStartQueuedRecord() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val account = MailAccountConfig(address = UUID.randomUUID().toString() + "@example.org",
            imapHost = "imap.example.org", smtpHost = "smtp.example.org").validated()
        val id = UUID.randomUUID().toString()
        val namespace = "outbox:" + account.cacheIdentity()
        try {
            val record = MailOutboxLedger.register(context, account, id, "a".repeat(64))
            val changed = account.copy(smtpHost = "other.example.org")
            assertEquals(record, MailOutboxLedger.read(context, changed, id))
            assertNull(MailOutboxLedger.advance(context, changed, id, 0, MailOutboxEvent.START))
            assertEquals(record, MailOutboxLedger.read(context, account, id))
        } finally {
            MailIndexStore.save(context, namespace, mapOf("meta" to mapOf("account" to namespace)))
        }
    }
}
