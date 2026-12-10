// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context

internal object MailDraftStore {
    private fun namespace(account: MailAccountConfig) = "drafts:" + account.cacheIdentity()

    private const val CHUNK_BYTES = 96 * 1024
    private fun chunkPrefix(id: String) = "attachment:$id:"
    private fun chunkKey(id: String, index: Int, chunk: Int) = chunkPrefix(id) + "$index:$chunk"

    private fun metadata(fields: Map<String, String>, attachments: List<OutgoingMailAttachment> = emptyList()): MailDraft =
        MailDraft(to = fields["to"].orEmpty(), subject = fields["subject"].orEmpty(), text = fields["text"].orEmpty(),
            replyToMessageId = fields["reply"].orEmpty().ifBlank { null },
            receipts = MailReceiptOptions(fields["dsn"].toBoolean(), fields["mdn"].toBoolean()),
            cc = fields["cc"].orEmpty(), bcc = fields["bcc"].orEmpty(), id = fields.getValue("id"), attachments = attachments)

    @Synchronized
    fun load(context: Context, account: MailAccountConfig): List<MailDraft> =
        MailIndexStore.loadMatching(context, namespace(account)) { it["type"] == "draft" }.values
            .sortedByDescending { it["updated"]?.toLongOrNull() ?: 0L }.map { metadata(it) }

    @Synchronized
    fun open(context: Context, account: MailAccountConfig, id: String): MailDraft {
        val ns = namespace(account)
        val fields = requireNotNull(MailIndexStore.readRecord(context, ns, id))
        require(fields["type"] == "draft" && fields["id"] == id)
        val count = fields["attachmentCount"]?.toInt() ?: 0
        require(count in 0..5)
        var total = 0
        val attachments = (0 until count).map { index ->
            val size = fields.getValue("attachmentSize$index").toInt()
            require(size in 0..(MAX_ATTACHMENT_BYTES - total))
            total += size
            val bytes = ByteArray(size)
            var offset = 0
            var chunk = 0
            while (offset < size) {
                val record = requireNotNull(MailIndexStore.readRecord(context, ns, chunkKey(id, index, chunk++)))
                val part = java.util.Base64.getDecoder().decode(record.getValue("data"))
                require(part.size == minOf(CHUNK_BYTES, size - offset))
                part.copyInto(bytes, offset)
                offset += part.size
            }
            OutgoingMailAttachment(safeMailFileName(fields.getValue("attachmentName$index")), bytes,
                safeMailMimeType(fields["attachmentMime$index"]))
        }
        return metadata(fields, attachments)
    }

    @Synchronized
    fun save(context: Context, account: MailAccountConfig, draft: MailDraft) {
        require(draft.attachments.size <= 5 && draft.attachments.sumOf { it.bytes.size.toLong() } <= MAX_ATTACHMENT_BYTES)
        val ns = namespace(account)
        val rows = MailIndexStore.load(context, ns).toMutableMap()
        rows.keys.removeAll { it.startsWith(chunkPrefix(draft.id)) }
        rows["meta"] = mapOf("account" to ns)
        rows[draft.id] = buildMap {
            putAll(mapOf("type" to "draft", "id" to draft.id, "to" to draft.to,
                "cc" to draft.cc, "bcc" to draft.bcc, "subject" to draft.subject, "text" to draft.text,
                "reply" to draft.replyToMessageId.orEmpty(), "dsn" to draft.receipts.delivery.toString(),
                "mdn" to draft.receipts.read.toString(), "updated" to System.currentTimeMillis().toString(),
                "attachmentCount" to draft.attachments.size.toString()))
            draft.attachments.forEachIndexed { index, attachment ->
                put("attachmentName$index", safeMailFileName(attachment.name))
                put("attachmentSize$index", attachment.bytes.size.toString())
                put("attachmentMime$index", safeMailMimeType(attachment.mimeType))
                var offset = 0
                var chunk = 0
                while (offset < attachment.bytes.size) {
                    val end = minOf(offset + CHUNK_BYTES, attachment.bytes.size)
                    rows[chunkKey(draft.id, index, chunk++)] = mapOf("type" to "attachment",
                        "data" to java.util.Base64.getEncoder().encodeToString(attachment.bytes.copyOfRange(offset, end)))
                    offset = end
                }
            }
        }
        // The entire draft and its encrypted chunks are committed atomically.
        MailIndexStore.save(context, ns, rows)
    }

    @Synchronized
    fun remove(context: Context, account: MailAccountConfig, id: String) {
        val ns = namespace(account)
        val rows = MailIndexStore.load(context, ns).toMutableMap()
        if (rows.remove(id) != null) {
            rows.keys.removeAll { it.startsWith(chunkPrefix(id)) }
            rows["meta"] = mapOf("account" to ns)
            MailIndexStore.save(context, ns, rows)
        }
    }
}

internal fun mailReplyDraft(header: MailHeader, ownAddress: String, all: Boolean): MailDraft {
    val to = mailAddresses(header.replyTo.ifBlank { header.sender }).filterNot { it.equals(ownAddress, true) }
    val cc = if (all) (mailAddresses(header.recipient) + mailAddresses(header.cc))
        .filterNot { address -> address.equals(ownAddress, true) || to.any { it.equals(address, true) } }
        .distinctBy { it.lowercase(java.util.Locale.ROOT) } else emptyList()
    return MailDraft(to = to.joinToString(", "), cc = cc.joinToString(", "),
        subject = if (header.subject.startsWith("Re:", true)) header.subject else "Re: " + header.subject,
        replyToMessageId = header.messageId.ifBlank { null })
}

internal fun mailForwardDraft(header: MailHeader, body: MailBody): MailDraft {
    val limit = 128 * 1024
    val marker = "\n[Podgląd skrócony]"
    val content = "\n\n--- Przekazana wiadomość ---\nOd: " + header.sender + "\nTemat: " + header.subject + "\n\n" + body.text
    val text = if (!body.truncated && content.length <= limit) content else {
        var end = minOf(content.length, limit - marker.length)
        if (end > 0 && end < content.length && Character.isHighSurrogate(content[end - 1]) && Character.isLowSurrogate(content[end])) end--
        content.substring(0, end) + marker
    }
    return MailDraft(subject = if (header.subject.startsWith("Fwd:", true)) header.subject else "Fwd: " + header.subject,
        text = text)
}
