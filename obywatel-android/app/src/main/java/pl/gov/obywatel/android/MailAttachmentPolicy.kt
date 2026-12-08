// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.InputStream
import java.io.ByteArrayOutputStream

internal const val MAX_ATTACHMENT_BYTES = 16 * 1024 * 1024
internal data class MailAttachmentEntry(val id: String, val name: String, val size: Int)
internal data class OutgoingMailAttachment(val name: String, val bytes: ByteArray, val mimeType: String = "application/octet-stream")

internal fun safeMailFileName(name: String): String =
    name.substringAfterLast('/').substringAfterLast('\\')
        .filterNot { it.isISOControl() || it in ":*?\"<>|" }
        .trim().take(180).takeUnless { it.isBlank() || it == "." || it == ".." } ?: "zalacznik"

/** Keep the original media type without importing untrusted MIME header parameters. */
internal fun safeMailMimeType(value: String?): String =
    value.orEmpty().substringBefore(';').trim().lowercase(java.util.Locale.ROOT)
        .takeIf { it.length <= 127 && it.matches(Regex("[a-z0-9!#internal fun readMailBytes^_.+-]+/[a-z0-9!#internal fun readMailBytes^_.+-]+")) }
        ?: "application/octet-stream"

internal fun readMailBytes(input: InputStream, limit: Int): ByteArray {
    require(limit in 0..MAX_ATTACHMENT_BYTES)
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        if (n == 0) continue
        require(n <= limit - out.size()) { "Załącznik przekracza limit rozmiaru." }
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}
