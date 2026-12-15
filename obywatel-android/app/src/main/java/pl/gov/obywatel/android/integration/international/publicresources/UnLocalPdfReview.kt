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
