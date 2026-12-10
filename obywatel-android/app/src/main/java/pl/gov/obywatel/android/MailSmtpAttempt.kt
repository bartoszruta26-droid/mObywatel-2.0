// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException

internal enum class MailSmtpFailurePhase { BEFORE_SUBMISSION, OUTCOME_UNKNOWN }

internal sealed class MailSmtpAttempt<out T> {
    data class Accepted<T>(val result: T) : MailSmtpAttempt<T>()
    data class Failed(val phase: MailSmtpFailurePhase) : MailSmtpAttempt<Nothing>()
}

/** A result is accepted only after the actual submission boundary was reached.
 *  Any failure at or after that boundary is conservatively uncertain, including partial delivery.
 *  Cancellation propagates; durable in-flight state must be recovered as uncertain by the caller.
 */
internal fun <T> mailSmtpAttempt(operation: (() -> Unit) -> T): MailSmtpAttempt<T> {
    var started = false
    return try {
        val result = operation {
            check(!started) { "Powtórne rozpoczęcie nadawania." }
            started = true
        }
        if (started) MailSmtpAttempt.Accepted(result)
        else MailSmtpAttempt.Failed(MailSmtpFailurePhase.OUTCOME_UNKNOWN)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        MailSmtpAttempt.Failed(if (started) MailSmtpFailurePhase.OUTCOME_UNKNOWN else MailSmtpFailurePhase.BEFORE_SUBMISSION)
    }
}
