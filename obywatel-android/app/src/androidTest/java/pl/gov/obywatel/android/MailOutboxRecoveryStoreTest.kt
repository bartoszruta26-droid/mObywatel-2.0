// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class MailOutboxRecoveryStoreTest {
    @Test fun recoveryDoesNotEnterActiveGateAndChangesOnlyInterruptedRecords() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val account = MailAccountConfig(address = UUID.randomUUID().toString() + "@example.org",
            imapHost = "imap.example.org", smtpHost = "smtp.example.org").validated()
        val interrupted = MailDraft(to = "a@example.org", text = "interrupted")
        val waiting = MailDraft(to = "b@example.org", text = "waiting")
        val identity = account.cacheIdentity()
        val namespaces = listOf("outbox:$identity",
            "outbox-payload:$identity:" + interrupted.id, "outbox-payload:$identity:" + waiting.id)
        try {
            MailOutboxQueue.enqueue(context, account, interrupted)
            val queued = MailOutboxQueue.enqueue(context, account, waiting)
            val claim = requireNotNull(MailOutboxQueue.claim(context, account, interrupted.id, 0))
            checkNotNull(mailOutboxProcessGate.tryRun {
                assertNull(MailOutboxQueue.recoverInterrupted(context, account))
                assertEquals(claim.record, MailOutboxLedger.read(context, account, interrupted.id))
                Unit
            })
            val changed = account.copy(smtpHost = "other.example.org")
            assertEquals(1, MailOutboxQueue.recoverInterrupted(context, changed))
            val recovered = MailOutboxLedger.read(context, account, interrupted.id)
            assertEquals(MailOutboxState.UNCERTAIN, recovered?.state)
            assertEquals(2L, recovered?.revision)
            assertEquals(queued, MailOutboxLedger.read(context, account, waiting.id))
            assertEquals(0, MailOutboxQueue.recoverInterrupted(context, changed))
            assertNull(MailOutboxQueue.claim(context, account, interrupted.id, 2))
        } finally {
            namespaces.forEach { MailIndexStore.save(context, it, mapOf("meta" to mapOf("account" to it))) }
        }
    }
}
