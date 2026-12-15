// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

internal enum class HealthFileStatus { AVAILABLE, TOO_LARGE, INVALID_DATA, READ_ERROR }
internal data class HealthFileResult(val status: HealthFileStatus, val review: FhirLocalReviewResult? = null, val reference: HealthClassificationReference? = null, val whoEntityId: String? = null)

/** Transient selected-file read only. Never persists, logs or transmits raw clinical content. */
internal object HealthFileImport {
    fun reviewFhir(open: () -> InputStream?): HealthFileResult = read(open, 500_000) { raw ->
        val review = FhirLocalReview.inspect(raw)
        val status = when (review.status) {
            FhirReviewStatus.PREVIEW_AVAILABLE -> HealthFileStatus.AVAILABLE
            FhirReviewStatus.TOO_LARGE -> HealthFileStatus.TOO_LARGE
            else -> HealthFileStatus.INVALID_DATA
        }
        HealthFileResult(status, review = review)
    }
    fun readClassification(open: () -> InputStream?): HealthFileResult = read(open, 4096) { raw ->
        val reference = ClassificationReferenceCodec.decode(raw)
        if (reference == null) HealthFileResult(HealthFileStatus.INVALID_DATA)
        else HealthFileResult(HealthFileStatus.AVAILABLE, reference = reference)
    }
    fun readWhoEntity(open: () -> InputStream?): HealthFileResult = read(open, 250_000) { raw ->
        val entity = WhoEntityJsonLd.decode(raw)
        if (entity == null) HealthFileResult(HealthFileStatus.INVALID_DATA)
        else HealthFileResult(HealthFileStatus.AVAILABLE, reference = entity.reference, whoEntityId = entity.entityId)
    }
    private fun read(open: () -> InputStream?, maxBytes: Int, parse: (String) -> HealthFileResult): HealthFileResult {
        return try {
            val stream = open() ?: return HealthFileResult(HealthFileStatus.READ_ERROR)
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val size = input.read(buffer, 0, minOf(buffer.size, maxBytes + 1 - out.size()))
                    if (size < 0) break
                    if (size == 0) throw IOException("Empty read")
                    out.write(buffer, 0, size)
                    if (out.size() > maxBytes) return HealthFileResult(HealthFileStatus.TOO_LARGE)
                }
                val raw = try {
                    Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(out.toByteArray())).toString().removePrefix("\uFEFF")
                } catch (_: java.nio.charset.CharacterCodingException) {
                    return HealthFileResult(HealthFileStatus.INVALID_DATA)
                }
                parse(raw)
            }
        } catch (_: IOException) {
            HealthFileResult(HealthFileStatus.READ_ERROR)
        } catch (_: SecurityException) {
            HealthFileResult(HealthFileStatus.READ_ERROR)
        }
    }
}
