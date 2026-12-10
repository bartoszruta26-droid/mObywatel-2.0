// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class MailOutboxPayloadRecordsTest {
    private val bytes = ByteArray(300000) { (it % 251).toByte() }
    private val draft = MailDraft(to = "a@example.org", cc = "c@example.org", bcc = "b@example.org",
        subject = "Żółć", text = "Treść 🦊", replyToMessageId = "", receipts = MailReceiptOptions(true, true),
        attachments = listOf(OutgoingMailAttachment("a.bin", bytes),
            OutgoingMailAttachment("pusty.txt", byteArrayOf(), "text/plain")))
    private val namespace = "synthetic"
    private val payload = MailOutboxPayload.capture(draft)
    private val rows = mailEncodeOutboxPayload(namespace, payload)

    @Test fun roundTripRestoresChunkedAndEmptyAttachments() {
        val restored = mailDecodeOutboxPayload(namespace, draft.id, rows)
        assertEquals(payload.fingerprint, restored.fingerprint)
        assertArrayEquals(bytes, restored.toDraft().attachments.first().bytes)
        assertEquals(0, restored.toDraft().attachments.last().bytes.size)
        assertEquals("", restored.toDraft().replyToMessageId)
        assertEquals(draft.receipts, restored.toDraft().receipts)
        assertEquals(setOf("meta", "payload", "chunk:0:0", "chunk:0:1", "chunk:0:2", "chunk:0:3"), rows.keys)
    }

    @Test fun invalidRecordsFailClosed() {
        val meta = rows.getValue("payload")
        val chunk = rows.getValue("chunk:0:0")
        val modified = Base64.getDecoder().decode(chunk.getValue("data")).apply { this[0] = 42 }
        val invalids = listOf(rows - "chunk:0:0", rows + ("chunk:0:9" to chunk),
            rows + ("chunk:0:0" to (chunk + ("data" to Base64.getEncoder().encodeToString(modified)))),
            rows + ("payload" to (meta + ("text" to "changed"))),
            rows + ("payload" to (meta + ("count" to "6"))),
            rows + ("payload" to (meta + ("size0" to "-1"))),
            rows + ("meta" to mapOf("account" to "other")),
            rows + ("payload" to (meta + ("dsn" to "maybe"))),
            rows + ("payload" to (meta + ("id" to "other"))),
            rows + ("payload" to (meta + ("fingerprint" to "bad"))))
        invalids.forEach { assertTrue(runCatching { mailDecodeOutboxPayload(namespace, draft.id, it) }.isFailure) }
    }

    @Test fun distinguishesAbsentReplyFromEmptyAndRejectsUnencodableText() {
        val absent = MailOutboxPayload.capture(draft.copy(replyToMessageId = null, attachments = emptyList()))
        assertNull(mailDecodeOutboxPayload(namespace, draft.id, mailEncodeOutboxPayload(namespace, absent)).toDraft().replyToMessageId)
        assertTrue(runCatching {
            mailEncodeOutboxPayload(namespace, MailOutboxPayload.capture(draft.copy(text = "\uD800")))
        }.isFailure)
    }
}
