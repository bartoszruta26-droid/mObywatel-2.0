// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.MessageDigest
import java.util.Locale

internal fun MailAccountConfig.cacheIdentity(): String =
    MessageDigest.getInstance("SHA-256").digest(listOf(address, login, imapHost, imapPort, pop3Host, pop3Port).joinToString("\u0000").toByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 255) }

internal data class MailFolderEntry(val path: String, val label: String, val role: String, val syncedAt: Long = 0L)
internal data class MailHeader(val folder: String, val validity: Long, val uid: Long,
    val subject: String, val sender: String, val recipient: String, val date: Long, val seen: Boolean, val popUid: String = "", val messageId: String = "", val replyTo: String = "", val cc: String = "") {
    val key: String get() = "$folder\u0000$validity\u0000$uid\u0000$popUid"
    fun matches(query: String): Boolean {
        val text = "$subject $sender $recipient $cc $folder".lowercase(Locale.ROOT)
        return query.lowercase(Locale.ROOT).trim().split(Regex("\\s+")).all { it in text }
    }
}
internal data class MailSnapshot(val folders: List<MailFolderEntry> = emptyList(),
    val headers: List<MailHeader> = emptyList(), val updated: Long = 0)
internal data class MailBody(val text: String, val truncated: Boolean)

internal fun mailPageRange(endInclusive: Int, pageSize: Int): IntRange? {
    require(pageSize > 0)
    return if (endInclusive <= 0) null else maxOf(1, endInclusive - pageSize + 1)..endInclusive
}
