// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.MessageDigest

/** An in-memory immutable snapshot; durable storage and sending are separate. */
internal class MailOutboxPayload private constructor(private val snapshot: MailDraft) {
    val draftId: String get() = snapshot.id
    val fingerprint: String = fingerprintOf(snapshot)

    /** Each caller gets its own attachment buffers. */
    fun toDraft(): MailDraft = snapshot.detached()

    companion object {
        fun capture(draft: MailDraft): MailOutboxPayload {
            require(draft.attachments.size <= 5 && draft.attachments.sumOf { it.bytes.size.toLong() } <= MAX_ATTACHMENT_BYTES)
            return MailOutboxPayload(draft.detached())
        }

        private fun MailDraft.detached(): MailDraft = copy(attachments = attachments.map { it.copy(bytes = it.bytes.copyOf()) })

        private fun fingerprintOf(draft: MailDraft): String {
            val digest = MessageDigest.getInstance("SHA-256")
            fun number(value: Int) {
                for (shift in 24 downTo 0 step 8) digest.update((value ushr shift).toByte())
            }
            // Length-prefixed UTF-16 code units preserve even malformed surrogate distinctions.
            fun text(value: String) {
                number(value.length)
                for (ch in value) {
                    digest.update((ch.code ushr 8).toByte())
                    digest.update(ch.code.toByte())
                }
            }
            text("mail-outbox-payload-v1")
            text(draft.id); text(draft.to); text(draft.cc); text(draft.bcc)
            text(draft.subject); text(draft.text)
            val reply = draft.replyToMessageId
            number(if (reply == null) 0 else 1)
            if (reply != null) text(reply)
            number(if (draft.receipts.delivery) 1 else 0)
            number(if (draft.receipts.read) 1 else 0)
            number(draft.attachments.size)
            for (attachment in draft.attachments) {
                text(attachment.name); text(attachment.mimeType)
                number(attachment.bytes.size); digest.update(attachment.bytes)
            }
            return digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        }
    }
}
