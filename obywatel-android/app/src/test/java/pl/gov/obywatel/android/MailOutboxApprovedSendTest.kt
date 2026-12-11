// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test
import java.util.concurrent.CancellationException

class MailOutboxApprovedSendTest {
    private val queued = MailOutboxRecord("40e93b71-a213-4b9d-9f4b-8b9011c9a9e3", "a".repeat(64), "b".repeat(64))

    @Test fun neverSubmitsWithoutDurableEnqueue() {
        var submitted = 0
        check(runCatching { mailSubmitApprovedDraft<Unit>({ error("storage failed") }) { submitted++; MailOutboxExecution.NotClaimed } }.isFailure)
        check(submitted == 0)
        val sequence = mutableListOf<String>()
        val result = mailSubmitApprovedDraft<Unit>({ sequence.add("saved"); queued }) {
            check(it == queued)
            sequence.add("submit")
            MailOutboxExecution.NotClaimed
        }
        check(sequence == listOf("saved", "submit"))
        check(result.record == queued && result.execution == MailOutboxExecution.NotClaimed)
    }

    @Test fun existingNonQueuedStatesNeverSubmitAgain() {
        for (state in MailOutboxState.values().filter { it != MailOutboxState.QUEUED }) {
            val existing = queued.copy(state = state, revision = 2)
            val result = mailSubmitApprovedDraft<Unit>({ existing }) { error("must not submit") }
            check(result.record == existing && result.execution == null)
            check(result.accepted == (state == MailOutboxState.ACCEPTED))
        }
    }

    @Test fun acceptedAttemptAndUnknownFailureAreDistinct() {
        val accepted = queued.copy(state = MailOutboxState.ACCEPTED, revision = 2)
        val result = mailSubmitApprovedDraft({ queued }) { MailOutboxExecution.Recorded(accepted, MailSmtpAttempt.Accepted("ok")) }
        check(result.accepted && result.record == accepted)
        val failed = mailSubmitApprovedDraft<Unit>({ queued }) { error("lost result") }
        check(!failed.accepted && failed.execution == MailOutboxExecution.Unconfirmed)
        val cancelled = CancellationException("cancelled")
        check(runCatching { mailSubmitApprovedDraft<Unit>({ queued }) { throw cancelled } }.exceptionOrNull() === cancelled)
    }
}
