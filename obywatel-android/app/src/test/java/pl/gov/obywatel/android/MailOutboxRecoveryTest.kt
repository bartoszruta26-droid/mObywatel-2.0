// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class MailOutboxRecoveryTest {
    private val binding = "a".repeat(64)
    private val payload = MailOutboxPayload.capture(MailDraft(to = "test@example.org", text = "approved"))
    private class Store(var record: MailOutboxRecord?) : MailOutboxPersistence {
        var writes = 0
        var failAfterWrite = false
        override fun readRecord(id: String) = record
        override fun readPayload(id: String): MailOutboxPayload? = error("Recovery must not read message content")
        override fun savePayload(payload: MailOutboxPayload) = error("Recovery must not save message content")
        override fun register(id: String, fingerprint: String): MailOutboxRecord = error("Recovery must not enqueue")
        override fun advance(id: String, revision: Long, event: MailOutboxEvent): MailOutboxRecord? {
            check(event == MailOutboxEvent.RECOVER_INTERRUPTED)
            val next = record?.advance(revision, "b".repeat(64), event) ?: return null
            record = next
            writes++
            check(!failAfterWrite)
            return next
        }
    }
    private val inFlight = MailOutboxRecord(payload.draftId, binding, payload.fingerprint, MailOutboxState.IN_FLIGHT, 1)

    @Test fun interruptedRecordBecomesUncertainEvenAfterSmtpConfigurationChanged() {
        val store = Store(inFlight)
        val queue = MailOutboxCoordinator(store, "b".repeat(64))
        val recovered = checkNotNull(queue.recoverInterrupted(inFlight))
        check(recovered == inFlight.copy(state = MailOutboxState.UNCERTAIN, revision = 2))
        check(queue.recoverInterrupted(inFlight) == recovered)
        check(store.writes == 1)
        check(queue.claim(payload.draftId, 2) == null)
    }

    @Test fun recoveryNeverChangesOtherStatesOrStaleRecords() {
        for (state in MailOutboxState.values().filter { it != MailOutboxState.IN_FLIGHT }) {
            val record = inFlight.copy(state = state)
            val store = Store(record)
            check(MailOutboxCoordinator(store, binding).recoverInterrupted(record) == null)
            check(store.writes == 0)
        }
        val store = Store(inFlight.copy(revision = 3))
        val queue = MailOutboxCoordinator(store, binding)
        check(queue.recoverInterrupted(inFlight) == null)
        check(store.writes == 0)
        store.record = null
        check(queue.recoverInterrupted(inFlight) == null)
        check(store.writes == 0)
    }

    @Test fun lostWriteResponseIsReconciledWithoutAnotherMutation() {
        val store = Store(inFlight)
        val queue = MailOutboxCoordinator(store, binding)
        store.failAfterWrite = true
        check(runCatching { queue.recoverInterrupted(inFlight) }.isFailure)
        store.failAfterWrite = false
        check(queue.recoverInterrupted(inFlight)?.state == MailOutboxState.UNCERTAIN)
        check(store.writes == 1)
    }
}
