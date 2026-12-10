// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException
import org.junit.Test

class MailOutboxExecutionTest {
    private val payload = MailOutboxPayload.capture(MailDraft(to = "test@example.org", text = "approved"))
    private val binding = "a".repeat(64)
    private class Store(private val binding: String) : MailOutboxPersistence {
        var record: MailOutboxRecord? = null
        var payload: MailOutboxPayload? = null
        var failFinish = false
        override fun readRecord(id: String) = record
        override fun readPayload(id: String) = payload
        override fun savePayload(payload: MailOutboxPayload) { this.payload = payload }
        override fun register(id: String, fingerprint: String) = MailOutboxRecord(id, binding, fingerprint).also { record = it }
        override fun advance(id: String, revision: Long, event: MailOutboxEvent): MailOutboxRecord? {
            if (event != MailOutboxEvent.START && failFinish) error("write failed")
            return record?.advance(revision, binding, event)?.also { record = it }
        }
    }

    @Test fun onlyOneExplicitAttemptMaySubmitApprovedPayload() {
        val store = Store(binding)
        val queue = MailOutboxCoordinator(store, binding)
        queue.enqueue(payload)
        var sends = 0
        fun execute(revision: Long) = mailExecuteOutboxAttempt({ queue.claim(payload.draftId, revision) }, { draft ->
            check(draft.text == "approved")
            sends++
            MailSmtpAttempt.Accepted("accepted")
        }, queue::finish)
        check(execute(1) == MailOutboxExecution.NotClaimed)
        val result = execute(0)
        check(result is MailOutboxExecution.Recorded && result.record.state == MailOutboxState.ACCEPTED)
        check(store.record?.revision == 2L)
        check(execute(0) == MailOutboxExecution.NotClaimed)
        check(execute(2) == MailOutboxExecution.NotClaimed)
        check(sends == 1)
    }

    @Test fun mapsTransportFailuresAndUnexpectedExceptionsConservatively() {
        for (phase in MailSmtpFailurePhase.values()) {
            val store = Store(binding)
            val queue = MailOutboxCoordinator(store, binding)
            queue.enqueue(payload)
            val result = mailExecuteOutboxAttempt<Unit>({ queue.claim(payload.draftId, 0) },
                { MailSmtpAttempt.Failed(phase) }, queue::finish)
            val expected = if (phase == MailSmtpFailurePhase.BEFORE_SUBMISSION) MailOutboxState.RETRYABLE else MailOutboxState.UNCERTAIN
            check(result is MailOutboxExecution.Recorded && result.record.state == expected)
            check(store.record?.state == expected)
        }
        val store = Store(binding)
        val queue = MailOutboxCoordinator(store, binding)
        queue.enqueue(payload)
        val result = mailExecuteOutboxAttempt<Unit>({ queue.claim(payload.draftId, 0) }, { error("unexpected") }, queue::finish)
        check(result is MailOutboxExecution.Recorded && result.record.state == MailOutboxState.UNCERTAIN)
    }

    @Test fun failedFinalWriteAndCancellationNeverReplayTransmission() {
        val store = Store(binding)
        val queue = MailOutboxCoordinator(store, binding)
        queue.enqueue(payload)
        store.failFinish = true
        var sends = 0
        fun execute() = mailExecuteOutboxAttempt({ queue.claim(payload.draftId, 0) }, { sends++; MailSmtpAttempt.Accepted(Unit) }, queue::finish)
        check(execute() == MailOutboxExecution.Unconfirmed)
        check(store.record?.state == MailOutboxState.IN_FLIGHT)
        check(execute() == MailOutboxExecution.NotClaimed)
        check(sends == 1)
        val other = Store(binding)
        val otherQueue = MailOutboxCoordinator(other, binding)
        otherQueue.enqueue(payload)
        val cancellation = CancellationException("cancelled")
        check(runCatching { mailExecuteOutboxAttempt<Unit>({ otherQueue.claim(payload.draftId, 0) }, { throw cancellation }, otherQueue::finish) }.exceptionOrNull() === cancellation)
        check(other.record?.state == MailOutboxState.IN_FLIGHT)
    }
}
