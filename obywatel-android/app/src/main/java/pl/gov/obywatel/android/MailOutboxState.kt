// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal enum class MailOutboxState { QUEUED, IN_FLIGHT, RETRYABLE, UNCERTAIN, ACCEPTED, CANCELLED }
internal enum class MailOutboxEvent {
    START, ACCEPTED, FAILED_BEFORE_SUBMISSION, OUTCOME_UNKNOWN,
    RECOVER_INTERRUPTED, RETRY_CONFIRMED, ACCEPTANCE_VERIFIED, CANCEL
}

/** A pure transition policy; durable storage and transport integration are separate. */
internal fun mailOutboxTransition(state: MailOutboxState, event: MailOutboxEvent): MailOutboxState? = when (state) {
    MailOutboxState.QUEUED -> when (event) {
        MailOutboxEvent.START -> MailOutboxState.IN_FLIGHT
        MailOutboxEvent.CANCEL -> MailOutboxState.CANCELLED
        else -> null
    }
    MailOutboxState.IN_FLIGHT -> when (event) {
        MailOutboxEvent.ACCEPTED -> MailOutboxState.ACCEPTED
        MailOutboxEvent.FAILED_BEFORE_SUBMISSION -> MailOutboxState.RETRYABLE
        MailOutboxEvent.OUTCOME_UNKNOWN, MailOutboxEvent.RECOVER_INTERRUPTED -> MailOutboxState.UNCERTAIN
        else -> null
    }
    MailOutboxState.RETRYABLE -> when (event) {
        MailOutboxEvent.RETRY_CONFIRMED -> MailOutboxState.QUEUED
        MailOutboxEvent.CANCEL -> MailOutboxState.CANCELLED
        else -> null
    }
    MailOutboxState.UNCERTAIN -> if (event == MailOutboxEvent.ACCEPTANCE_VERIFIED) MailOutboxState.ACCEPTED else null
    MailOutboxState.ACCEPTED, MailOutboxState.CANCELLED -> null
}
