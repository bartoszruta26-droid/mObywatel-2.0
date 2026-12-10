// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** A local metadata preview, not verification of the full message or its attachments. */
internal data class MailOutboxPreview(val record: MailOutboxRecord, val subject: String?)

internal fun mailOutboxPreview(record: MailOutboxRecord, metadata: Map<String, String>?): MailOutboxPreview {
    val subject = metadata?.takeIf {
        it["type"] == "outbox-payload-v1" && it["id"] == record.draftId &&
            it["fingerprint"] == record.payloadFingerprint
    }?.get("subject")?.takeIf { it.length <= 1000 && '\r' !in it && '\n' !in it }
    return MailOutboxPreview(record, subject)
}

internal fun mailOutboxStateLabel(state: MailOutboxState): String = when (state) {
    MailOutboxState.QUEUED -> "Oczekuje na wysłanie"
    MailOutboxState.IN_FLIGHT -> "Rozpoczęta operacja — nie ponawiaj"
    MailOutboxState.RETRYABLE -> "Błąd przed nadaniem"
    MailOutboxState.UNCERTAIN -> "Wynik niepewny — nie ponawiaj"
    MailOutboxState.ACCEPTED -> "Zaakceptowana przez SMTP"
    MailOutboxState.CANCELLED -> "Anulowana"
}

internal fun mailSortOutboxPreviews(rows: List<MailOutboxPreview>): List<MailOutboxPreview> = rows.sortedWith(
    compareBy<MailOutboxPreview> {
        when (it.record.state) {
            MailOutboxState.UNCERTAIN -> 0
            MailOutboxState.IN_FLIGHT -> 1
            MailOutboxState.RETRYABLE -> 2
            MailOutboxState.QUEUED -> 3
            MailOutboxState.ACCEPTED -> 4
            MailOutboxState.CANCELLED -> 5
        }
    }.thenBy { it.record.draftId })
