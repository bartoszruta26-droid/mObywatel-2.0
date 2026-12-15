// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.io.IOException

internal enum class PopulationImportStatus { AVAILABLE, TOO_LARGE, INVALID_DATA, READ_ERROR }
internal data class PopulationImportResult(val status: PopulationImportStatus, val page: UnhcrPopulationPage? = null)

internal object PopulationFileImport {
    private const val MAX_BYTES = 500_000
    fun read(open: () -> InputStream?): PopulationImportResult {
        return try {
            val stream = open() ?: return PopulationImportResult(PopulationImportStatus.READ_ERROR)
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val size = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - out.size()))
                    if (size < 0) break
                    if (size == 0) throw IOException("Empty read")
                    out.write(buffer, 0, size)
                    if (out.size() > MAX_BYTES) return PopulationImportResult(PopulationImportStatus.TOO_LARGE)
                }
                val raw = try {
                    Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(out.toByteArray())).toString().removePrefix("\uFEFF")
                } catch (_: java.nio.charset.CharacterCodingException) {
                    return PopulationImportResult(PopulationImportStatus.INVALID_DATA)
                }
                val page = UnhcrPopulationPageDecoder.decode(raw)
                    ?: return PopulationImportResult(PopulationImportStatus.INVALID_DATA)
                PopulationImportResult(PopulationImportStatus.AVAILABLE, page)
            }
        } catch (_: IOException) {
            PopulationImportResult(PopulationImportStatus.READ_ERROR)
        } catch (_: SecurityException) {
            PopulationImportResult(PopulationImportStatus.READ_ERROR)
        }
    }
}
