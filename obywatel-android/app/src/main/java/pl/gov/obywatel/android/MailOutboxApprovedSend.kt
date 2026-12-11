// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException

internal data class MailApprovedSend<out T>(val record: MailOutboxRecord, val execution: MailOutboxExecution<T>?) {
    val accepted: Boolean get() = record.state == MailOutboxState.ACCEPTED
}

/** One explicitly approved draft: durable enqueue first, then at most one claim and transmission.
 * Existing non-queued records are not sent again. An ambiguous transport result is not a retry.
 */
internal fun <T> mailSubmitApprovedDraft(enqueue: () -> MailOutboxRecord,
    submit: (MailOutboxRecord) -> MailOutboxExecution<T>): MailApprovedSend<T> {
    val record = enqueue()
    if (record.state != MailOutboxState.QUEUED) return MailApprovedSend(record, null)
    val execution = try {
        submit(record)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        MailOutboxExecution.Unconfirmed
    }
    return MailApprovedSend((execution as? MailOutboxExecution.Recorded)?.record ?: record, execution)
}
