// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Explicit local actions; neither action submits a message to SMTP. */
internal enum class MailOutboxUserAction(val event: MailOutboxEvent) {
    CANCEL(MailOutboxEvent.CANCEL),
    REQUEUE(MailOutboxEvent.RETRY_CONFIRMED)
}

internal fun mailOutboxUserActionTarget(observed: MailOutboxRecord, binding: String,
    action: MailOutboxUserAction): MailOutboxRecord? =
    observed.advance(observed.revision, binding, action.event)

/** Caller serializes access and checks the immutable payload before requeueing.
 * An identical committed result can be reconciled after a lost write response.
 */
internal fun mailApplyOutboxUserAction(observed: MailOutboxRecord, binding: String,
    action: MailOutboxUserAction, read: () -> MailOutboxRecord?, validatePayload: () -> Unit,
    advance: (MailOutboxEvent) -> MailOutboxRecord?): MailOutboxRecord? {
    val expected = mailOutboxUserActionTarget(observed, binding, action) ?: return null
    val current = read() ?: return null
    if (current == expected) return current
    if (current != observed) return null
    if (action == MailOutboxUserAction.REQUEUE) validatePayload()
    val next = advance(action.event) ?: return null
    check(next == expected && read() == expected)
    return next
}
