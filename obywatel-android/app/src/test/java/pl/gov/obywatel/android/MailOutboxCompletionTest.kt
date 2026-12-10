// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class MailOutboxCompletionTest {
    private val binding = "a".repeat(64)
    private val payload = MailOutboxPayload.capture(MailDraft(to = "test@example.org", text = "approved"))

    private class Store(private val binding: String) : MailOutboxPersistence {
        var record: MailOutboxRecord? = null
        var payload: MailOutboxPayload? = null
        var writes = 0
        var failAfterWrite = false
        override fun readRecord(id: String) = record
        override fun readPayload(id: String) = payload
        override fun savePayload(payload: MailOutboxPayload) { this.payload = payload }
        override fun register(id: String, fingerprint: String) = MailOutboxRecord(id, binding, fingerprint).also { record = it }
        override fun advance(id: String, revision: Long, event: MailOutboxEvent): MailOutboxRecord? {
            val next = record?.advance(revision, binding, event) ?: return null
            record = next
            writes++
            check(!failAfterWrite)
            return next
        }
    }

    @Test fun outcomesArePersistedOnceAndConflictingResultsRejected() {
        val expected = mapOf(MailOutboxCompletion.ACCEPTED to MailOutboxState.ACCEPTED,
            MailOutboxCompletion.FAILED_BEFORE_SUBMISSION to MailOutboxState.RETRYABLE,
            MailOutboxCompletion.OUTCOME_UNKNOWN to MailOutboxState.UNCERTAIN)
        for ((outcome, state) in expected) {
            val store = Store(binding)
            val queue = MailOutboxCoordinator(store, binding)
            queue.enqueue(payload)
            val claim = checkNotNull(queue.claim(payload.draftId, 0))
            val next = checkNotNull(queue.finish(claim, outcome))
            check(next.state == state && next.revision == 2L)
            check(store.record == next)
            check(queue.finish(claim, outcome) == next)
            check(store.writes == 2)
            for (other in expected.keys - outcome) check(queue.finish(claim, other) == null)
        }
    }

    @Test fun lostWriteResponseCanBeReconciledWithoutRepeatingSubmission() {
        val store = Store(binding)
        val queue = MailOutboxCoordinator(store, binding)
        queue.enqueue(payload)
        val claim = checkNotNull(queue.claim(payload.draftId, 0))
        store.failAfterWrite = true
        check(runCatching { queue.finish(claim, MailOutboxCompletion.ACCEPTED) }.isFailure)
        store.failAfterWrite = false
        check(queue.finish(claim, MailOutboxCompletion.ACCEPTED)?.state == MailOutboxState.ACCEPTED)
        check(store.writes == 2)
        check(queue.claim(payload.draftId, 2) == null)
    }

    @Test fun rejectsWrongBindingAndPayloadAndDoesNotNeedToReloadBodyAfterSending() {
        val store = Store(binding)
        val queue = MailOutboxCoordinator(store, binding)
        queue.enqueue(payload)
        val claim = checkNotNull(queue.claim(payload.draftId, 0))
        val wrong = MailOutboxCoordinator(store, "b".repeat(64))
        check(wrong.finish(claim, MailOutboxCompletion.ACCEPTED) == null)
        val changed = MailOutboxPayload.capture(payload.toDraft().copy(text = "different"))
        check(queue.finish(claim.copy(payload = changed), MailOutboxCompletion.ACCEPTED) == null)
        check(store.writes == 1)
        store.payload = null
        check(queue.finish(claim, MailOutboxCompletion.OUTCOME_UNKNOWN)?.state == MailOutboxState.UNCERTAIN)
        check(store.writes == 2)
    }
}
