// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.Base64
import java.util.UUID

private const val OUTBOX_CHUNK_BYTES = 96 * 1024
private const val OUTBOX_PAYLOAD_TYPE = "outbox-payload-v1"
private fun outboxChunkKey(index: Int, chunk: Int) = "chunk:$index:$chunk"

private fun checkOutboxText(value: String, limit: Int) {
    require(value.length <= limit && Charsets.UTF_8.newEncoder().canEncode(value))
}

private fun validateOutboxDraft(draft: MailDraft) {
    require(UUID.fromString(draft.id).toString() == draft.id)
    listOf(draft.to, draft.cc, draft.bcc).forEach { checkOutboxText(it, 4096) }
    checkOutboxText(draft.subject, 1000)
    checkOutboxText(draft.text, 128 * 1024)
    draft.replyToMessageId?.let { checkOutboxText(it, 998) }
    require(draft.attachments.size <= 5 && draft.attachments.sumOf { it.bytes.size.toLong() } <= MAX_ATTACHMENT_BYTES)
    draft.attachments.forEach {
        checkOutboxText(it.name, 180)
        checkOutboxText(it.mimeType, 127)
    }
}

/** Records are committed together through MailIndexStore, never as individual attachment writes. */
internal fun mailEncodeOutboxPayload(namespace: String, payload: MailOutboxPayload): Map<String, Map<String, String>> {
    val draft = payload.toDraft()
    validateOutboxDraft(draft)
    val rows = linkedMapOf("meta" to mapOf("account" to namespace))
    val fields = linkedMapOf("type" to OUTBOX_PAYLOAD_TYPE, "id" to draft.id, "fingerprint" to payload.fingerprint,
        "to" to draft.to, "cc" to draft.cc, "bcc" to draft.bcc, "subject" to draft.subject, "text" to draft.text,
        "hasReply" to (draft.replyToMessageId != null).toString(), "reply" to draft.replyToMessageId.orEmpty(),
        "dsn" to draft.receipts.delivery.toString(), "mdn" to draft.receipts.read.toString(),
        "count" to draft.attachments.size.toString())
    draft.attachments.forEachIndexed { index, attachment ->
        fields["name$index"] = attachment.name
        fields["mime$index"] = attachment.mimeType
        fields["size$index"] = attachment.bytes.size.toString()
        var offset = 0
        var chunk = 0
        while (offset < attachment.bytes.size) {
            val end = minOf(offset + OUTBOX_CHUNK_BYTES, attachment.bytes.size)
            rows[outboxChunkKey(index, chunk++)] = mapOf("type" to "chunk",
                "data" to Base64.getEncoder().encodeToString(attachment.bytes.copyOfRange(offset, end)))
            offset = end
        }
    }
    rows["payload"] = fields
    return rows
}

internal fun mailDecodeOutboxPayload(namespace: String, id: String,
    rows: Map<String, Map<String, String>>): MailOutboxPayload {
    require(rows["meta"]?.get("account") == namespace)
    val fields = rows.getValue("payload")
    require(fields.getValue("type") == OUTBOX_PAYLOAD_TYPE && fields.getValue("id") == id)
    val expected = fields.getValue("fingerprint")
    require(expected.matches(Regex("[0-9a-f]{64}")))
    val count = fields.getValue("count").toInt()
    require(count in 0..5)
    val expectedKeys = mutableSetOf("meta", "payload")
    var total = 0
    val attachments = (0 until count).map { index ->
        val size = fields.getValue("size$index").toInt()
        require(size in 0..(MAX_ATTACHMENT_BYTES - total))
        total += size
        val bytes = ByteArray(size)
        var offset = 0
        var chunk = 0
        while (offset < size) {
            val key = outboxChunkKey(index, chunk++)
            expectedKeys.add(key)
            val row = rows.getValue(key)
            require(row.getValue("type") == "chunk")
            val data = row.getValue("data")
            val partSize = minOf(OUTBOX_CHUNK_BYTES, size - offset)
            require(data.length == ((partSize + 2) / 3) * 4)
            val part = Base64.getDecoder().decode(data)
            require(part.size == partSize)
            part.copyInto(bytes, offset)
            offset += part.size
        }
        OutgoingMailAttachment(fields.getValue("name$index"), bytes, fields.getValue("mime$index"))
    }
    require(rows.keys == expectedKeys)
    val reply = fields.getValue("reply")
    val hasReply = fields.getValue("hasReply").toBooleanStrict()
    require(hasReply || reply.isEmpty())
    val draft = MailDraft(to = fields.getValue("to"), subject = fields.getValue("subject"), text = fields.getValue("text"),
        replyToMessageId = if (hasReply) reply else null, attachments = attachments,
        receipts = MailReceiptOptions(fields.getValue("dsn").toBooleanStrict(), fields.getValue("mdn").toBooleanStrict()),
        cc = fields.getValue("cc"), bcc = fields.getValue("bcc"), id = id)
    validateOutboxDraft(draft)
    return MailOutboxPayload.capture(draft).also { require(it.fingerprint == expected) { "Kopia wiadomości jest niespójna." } }
}
