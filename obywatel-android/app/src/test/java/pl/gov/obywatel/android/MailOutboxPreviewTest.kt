// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class MailOutboxPreviewTest {
    private val id = "40e93b71-a213-4b9d-9f4b-8b9011c9a9e3"
    private val record = MailOutboxRecord(id, "a".repeat(64), "b".repeat(64))
    private val metadata = mapOf("type" to "outbox-payload-v1", "id" to id,
        "fingerprint" to record.payloadFingerprint, "subject" to "Temat", "text" to "private body")

    @Test fun previewRequiresMatchingMetadataWithoutReadingBody() {
        check(mailOutboxPreview(record, metadata).subject == "Temat")
        check(mailOutboxPreview(record, metadata + ("subject" to "")).subject == "")
        check(mailOutboxPreview(record, null).subject == null)
        check(mailOutboxPreview(record, metadata + ("id" to "wrong")).subject == null)
        check(mailOutboxPreview(record, metadata + ("fingerprint" to "c".repeat(64))).subject == null)
        check(mailOutboxPreview(record, metadata + ("type" to "wrong")).subject == null)
        check(mailOutboxPreview(record, metadata - "subject").subject == null)
        check(mailOutboxPreview(record, metadata + ("subject" to "a".repeat(1001))).subject == null)
    }

    @Test fun everyStateHasDistinctLabelAndUncertainIsNotPresentedAsRetryable() {
        val labels = MailOutboxState.values().map(::mailOutboxStateLabel)
        check(labels.toSet().size == 6)
        check(mailOutboxStateLabel(MailOutboxState.UNCERTAIN) == "Wynik niepewny — nie ponawiaj")
        check(mailOutboxStateLabel(MailOutboxState.ACCEPTED) == "Zaakceptowana przez SMTP")
        check(mailOutboxStateLabel(MailOutboxState.RETRYABLE) == "Błąd przed nadaniem")
        val ordered = mailSortOutboxPreviews(MailOutboxState.values().reversed().map {
            mailOutboxPreview(record.copy(state = it), metadata)
        })
        check(ordered.map { it.record.state } == listOf(MailOutboxState.UNCERTAIN, MailOutboxState.IN_FLIGHT,
            MailOutboxState.RETRYABLE, MailOutboxState.QUEUED, MailOutboxState.ACCEPTED, MailOutboxState.CANCELLED))
    }
}
