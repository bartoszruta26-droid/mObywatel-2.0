// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException

internal sealed class MailOutboxExecution<out T> {
    object NotClaimed : MailOutboxExecution<Nothing>()
    object Unconfirmed : MailOutboxExecution<Nothing>()
    data class Recorded<T>(val record: MailOutboxRecord, val attempt: MailSmtpAttempt<T>) : MailOutboxExecution<T>()
}

/** Executes at most one explicitly requested attempt. The caller must supply a durable claim
 * and a transport that never retries. Unconfirmed is not permission to send again.
 */
internal fun <T> mailExecuteOutboxAttempt(claim: () -> MailOutboxClaim?,
    send: (MailDraft) -> MailSmtpAttempt<T>,
    finish: (MailOutboxClaim, MailOutboxCompletion) -> MailOutboxRecord?): MailOutboxExecution<T> {
    val claimed = claim() ?: return MailOutboxExecution.NotClaimed
    val attempt = try {
        send(claimed.payload.toDraft())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        MailSmtpAttempt.Failed(MailSmtpFailurePhase.OUTCOME_UNKNOWN)
    }
    val completion = when (attempt) {
        is MailSmtpAttempt.Accepted -> MailOutboxCompletion.ACCEPTED
        is MailSmtpAttempt.Failed -> when (attempt.phase) {
            MailSmtpFailurePhase.BEFORE_SUBMISSION -> MailOutboxCompletion.FAILED_BEFORE_SUBMISSION
            MailSmtpFailurePhase.OUTCOME_UNKNOWN -> MailOutboxCompletion.OUTCOME_UNKNOWN
        }
    }
    val record = try {
        finish(claimed, completion)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    } ?: return MailOutboxExecution.Unconfirmed
    return MailOutboxExecution.Recorded(record, attempt)
}
