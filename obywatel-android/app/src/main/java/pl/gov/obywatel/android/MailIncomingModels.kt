// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

internal fun MailAccountConfig.cacheIdentity(): String =
    MessageDigest.getInstance("SHA-256").digest(listOf(address, login, imapHost, imapPort, pop3Host, pop3Port).joinToString("\u0000").toByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 255) }

internal data class MailFolderEntry(val path: String, val label: String, val role: String, val syncedAt: Long = 0L)
internal data class MailHeader(val folder: String, val validity: Long, val uid: Long,
    val subject: String, val sender: String, val recipient: String, val date: Long, val seen: Boolean, val popUid: String = "", val messageId: String = "", val replyTo: String = "", val cc: String = "") {
    val key: String get() = "$folder\u0000$validity\u0000$uid\u0000$popUid"
    fun matches(query: String): Boolean = matchesSearchTerms(mailSearchTerms(query))

    internal fun matchesSearchTerms(terms: List<String>): Boolean {
        if (terms.isEmpty()) return true
        val text = mailSearchText("$subject $sender $recipient $cc $folder")
        return terms.all { it in text }
    }
}

private val mailSearchWhitespace = Regex("\\s+|\\p{Z}+")

/** Fold Polish letters for local discovery only; stored headers and addresses are unchanged. */
private fun mailSearchText(value: String): String {
    val normalized = if (value.all { it.code < 128 }) value else Normalizer.normalize(value, Normalizer.Form.NFC)
    val lower = normalized.lowercase(Locale.ROOT)
    if (lower.none { it in "ąćęłńóśźż" }) return lower
    return buildString(lower.length) {
        lower.forEach { ch ->
            append(when (ch) {
                'ą' -> 'a'; 'ć' -> 'c'; 'ę' -> 'e'; 'ł' -> 'l'; 'ń' -> 'n'
                'ó' -> 'o'; 'ś' -> 's'; 'ź', 'ż' -> 'z'; else -> ch
            })
        }
    }
}

internal fun mailSearchTerms(query: String): List<String> =
    mailSearchText(query).trim().split(mailSearchWhitespace).filter { it.isNotEmpty() }

internal data class MailSnapshot(val folders: List<MailFolderEntry> = emptyList(),
    val headers: List<MailHeader> = emptyList(), val updated: Long = 0)
internal data class MailBody(val text: String, val truncated: Boolean)

internal fun mailPageRange(endInclusive: Int, pageSize: Int): IntRange? {
    require(pageSize > 0)
    return if (endInclusive <= 0) null else maxOf(1, endInclusive - pageSize + 1)..endInclusive
}
