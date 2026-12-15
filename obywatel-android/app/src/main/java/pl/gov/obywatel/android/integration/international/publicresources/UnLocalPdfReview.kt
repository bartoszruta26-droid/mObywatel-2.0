// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import java.io.InputStream
import java.io.IOException
import java.security.MessageDigest

internal enum class UnPdfStatus { HEADER_MATCH, INVALID_HEADER, TOO_LARGE, READ_ERROR }
internal data class UnPdfResult(val status: UnPdfStatus, val bytes: Long = 0, val sha256: String? = null)

/** Byte-level inspection only: neither a PDF parser nor an authenticity check. */
internal object UnLocalPdfReview {
    const val MAX_BYTES = 20 * 1024 * 1024
    fun read(open: () -> InputStream?): UnPdfResult {
        return try {
            val stream = open() ?: return UnPdfResult(UnPdfStatus.READ_ERROR)
            stream.use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                val header = ByteArray(8)
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val count = input.read(buffer, 0, minOf(buffer.size.toLong(), MAX_BYTES.toLong() + 1 - total).toInt())
                    if (count < 0) break
                    if (count == 0) throw IOException("Empty read")
                    if (total + count > MAX_BYTES) return UnPdfResult(UnPdfStatus.TOO_LARGE)
                    if (total < header.size) {
                        buffer.copyInto(header, total.toInt(), 0, minOf(count, header.size - total.toInt()))
                    }
                    digest.update(buffer, 0, count)
                    total += count
                }
                val prefix = String(header, Charsets.US_ASCII)
                if (total < 8 || !Regex("%PDF-[12]\\.[0-9]").matches(prefix))
                    return UnPdfResult(UnPdfStatus.INVALID_HEADER)
                val hex = digest.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT, it.toInt() and 255) }
                UnPdfResult(UnPdfStatus.HEADER_MATCH, total, hex)
            }
        } catch (_: IOException) {
            UnPdfResult(UnPdfStatus.READ_ERROR)
        } catch (_: SecurityException) {
            UnPdfResult(UnPdfStatus.READ_ERROR)
        } catch (_: IllegalArgumentException) {
            UnPdfResult(UnPdfStatus.READ_ERROR)
        }
    }
}

/** A matching digest means byte equality with a reference, not authenticated origin. */
internal enum class UnPdfComparison { NO_REFERENCE, INVALID_REFERENCE, NO_RESULT, MATCH, DIFFERENT }
internal object UnPdfChecksum {
    private val pattern = Regex("[0-9a-fA-F]{64}")
    fun compare(result: UnPdfResult?, expected: String): UnPdfComparison {
        if (expected.length > 128) return UnPdfComparison.INVALID_REFERENCE
        val reference = expected.trim()
        if (reference.isEmpty()) return UnPdfComparison.NO_REFERENCE
        if (!pattern.matches(reference)) return UnPdfComparison.INVALID_REFERENCE
        val actual = result?.sha256
        if (result?.status != UnPdfStatus.HEADER_MATCH || actual == null || !pattern.matches(actual))
            return UnPdfComparison.NO_RESULT
        return if (actual.equals(reference, ignoreCase = true)) UnPdfComparison.MATCH else UnPdfComparison.DIFFERENT
    }
}

/** Viewer eligibility is only a local UI gate; it does not authenticate the file. */
internal object UnPdfViewerPolicy {
    fun canOpen(result: UnPdfResult?, scheme: String?): Boolean =
        scheme == "content" && result?.status == UnPdfStatus.HEADER_MATCH &&
            result.bytes in 8L..UnLocalPdfReview.MAX_BYTES.toLong() &&
            result.sha256?.matches(Regex("[0-9a-f]{64}")) == true
}
