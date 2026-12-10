// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailOutboxPayloadTest {
    @Test fun queuedSnapshotIsDetachedFromMutableAttachmentListAndBytes() {
        val raw = byteArrayOf(1, 2, 3)
        val attachments = mutableListOf(OutgoingMailAttachment("a.txt", raw, "text/plain"))
        val original = MailDraft(to = "a@example.org", subject = "Temat", text = "Treść",
            attachments = attachments, cc = "c@example.org", bcc = "b@example.org")
        val captured = MailOutboxPayload.capture(original)
        val digest = captured.fingerprint
        raw[0] = 9
        attachments.clear()
        assertArrayEquals(byteArrayOf(1, 2, 3), captured.toDraft().attachments.single().bytes)
        captured.toDraft().attachments.single().bytes[0] = 8
        assertEquals(1.toByte(), captured.toDraft().attachments.single().bytes[0])
        assertEquals(digest, captured.fingerprint)
        assertEquals(digest, MailOutboxPayload.capture(captured.toDraft()).fingerprint)
    }

    @Test fun fingerprintCoversEveryDeliveryRelevantFieldAndAttachmentOrder() {
        val original = MailDraft(to = "a@example.org", subject = "Temat", text = "Treść",
            attachments = listOf(OutgoingMailAttachment("a.txt", byteArrayOf(1, 2, 3), "text/plain")),
            cc = "c@example.org", bcc = "b@example.org")
        val digest = MailOutboxPayload.capture(original).fingerprint
        val changes = listOf(original.copy(to = "other@example.org"), original.copy(cc = ""),
            original.copy(bcc = ""), original.copy(subject = "Other"), original.copy(text = "Other"),
            original.copy(replyToMessageId = "<x@example.org>"), original.copy(replyToMessageId = ""),
            original.copy(receipts = MailReceiptOptions(true, false)),
            original.copy(receipts = MailReceiptOptions(false, true)),
            original.copy(id = java.util.UUID.randomUUID().toString()),
            original.copy(attachments = listOf(OutgoingMailAttachment("b.txt", byteArrayOf(1, 2, 3), "text/plain"))),
            original.copy(attachments = listOf(OutgoingMailAttachment("a.txt", byteArrayOf(1, 2, 4), "text/plain"))),
            original.copy(attachments = listOf(OutgoingMailAttachment("a.txt", byteArrayOf(1, 2, 3), "application/octet-stream"))),
            original.copy(attachments = emptyList()))
        changes.forEach { assertNotEquals(digest, MailOutboxPayload.capture(it).fingerprint) }
        val two = original.copy(attachments = original.attachments + OutgoingMailAttachment("b.txt", byteArrayOf(4)))
        assertNotEquals(MailOutboxPayload.capture(two).fingerprint,
            MailOutboxPayload.capture(two.copy(attachments = two.attachments.reversed())).fingerprint)
        assertNotEquals(MailOutboxPayload.capture(original.copy(text = "\uD800")).fingerprint,
            MailOutboxPayload.capture(original.copy(text = "\uD801")).fingerprint)
    }

    @Test fun enforcesExistingAttachmentLimitsBeforeSnapshot() {
        val draft = MailDraft()
        assertTrue(runCatching { MailOutboxPayload.capture(draft.copy(attachments = List(6) {
            OutgoingMailAttachment("a", byteArrayOf())
        })) }.isFailure)
        assertTrue(runCatching { MailOutboxPayload.capture(draft.copy(attachments = listOf(
            OutgoingMailAttachment("a", ByteArray(MAX_ATTACHMENT_BYTES + 1))
        ))) }.isFailure)
    }
}
