// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.MessageDigest
import java.util.UUID

/** Exact endpoint binding; contains no password or message content. */
internal fun mailOutboxBinding(address: String, login: String, host: String, port: String, startTls: Boolean): String {
    val identity = listOf(address, login, host, port, startTls.toString()).joinToString("") { "${it.length}:$it" }
    return MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 255) }
}

/** A durable state record, not the immutable message payload required for actual sending. */
internal data class MailOutboxRecord(
    val draftId: String,
    val binding: String,
    val payloadFingerprint: String,
    val state: MailOutboxState = MailOutboxState.QUEUED,
    val revision: Long = 0
) {
    init {
        require(UUID.fromString(draftId).toString() == draftId)
        require(binding.matches(Regex("[0-9a-f]{64}")))
        require(payloadFingerprint.matches(Regex("[0-9a-f]{64}")))
        require(revision >= 0)
    }

    fun advance(expectedRevision: Long, currentBinding: String, event: MailOutboxEvent): MailOutboxRecord? {
        if (revision != expectedRevision || revision == Long.MAX_VALUE) return null
        if (event in setOf(MailOutboxEvent.START, MailOutboxEvent.RETRY_CONFIRMED) && currentBinding != binding) return null
        val next = mailOutboxTransition(state, event) ?: return null
        return copy(state = next, revision = revision + 1)
    }

    fun encode(): Map<String, String> = mapOf("type" to "outbox-state-v2", "draftId" to draftId,
        "binding" to binding, "fingerprint" to payloadFingerprint, "state" to state.name, "revision" to revision.toString())

    companion object {
        fun decode(id: String, fields: Map<String, String>): MailOutboxRecord {
            require(fields.getValue("type") == "outbox-state-v2" && fields.getValue("draftId") == id)
            return MailOutboxRecord(id, fields.getValue("binding"), fields.getValue("fingerprint"),
                MailOutboxState.valueOf(fields.getValue("state")),
                fields.getValue("revision").toLong())
        }
    }
}
