// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Reads the PDF text layer and page image XObjects before raster OCR.
 *
 * PDFBox image XObjects are decoded at their embedded pixel dimensions and
 * re-encoded losslessly as PNG for the DOCX package. Text is not OCR'd again.
 * Placement of XObjects is deliberately marked as unknown in this first pass:
 * PDF resource dictionaries alone do not expose the transformation matrix
 * needed to reproduce exact on-page placement.
 */
internal class PdfNativeLayerExtractor(
    context: Context,
    private val contentResolver: ContentResolver
) {
    private val appContext = context.applicationContext

    fun extract(uri: Uri, displayName: String?): EditableDocument {
        require(uri.scheme == "content") { "PDF musi pochodzić z importu SAF." }
        PDFBoxResourceLoader.init(appContext)
        val descriptor = contentResolver.openInputStream(uri)
            ?: throw IOException("Nie można otworzyć źródłowego PDF.")
        descriptor.use { input ->
            PDDocument.load(input).use { pdf ->
                require(!pdf.isEncrypted) { "Zaszyfrowany PDF wymaga wcześniejszego odblokowania." }
                val pages = pdf.pages.mapIndexed { index, page ->
                    val pageNumber = index + 1
                    val text = PDFTextStripper().apply {
                        startPage = pageNumber
                        endPage = pageNumber
                        sortByPosition = true
                    }.getText(pdf).trim()

                    val blocks = mutableListOf<DocumentBlock>()
                    if (text.isNotEmpty()) {
                        blocks += TextDocumentBlock(
                            id = "pdf-text-$pageNumber",
                            text = text,
                            role = TextRole.PARAGRAPH,
                            readingOrder = 0,
                            provenance = BlockProvenance(
                                origin = BlockOrigin.PDF_TEXT_LAYER,
                                provider = "pdfbox-android"
                            )
                        )
                    }

                    var order = blocks.size
                    val resources = page.resources
                    if (resources != null) {
                        for (name in resources.xObjectNames) {
                            val xObject = resources.getXObject(name)
                            if (xObject is PDImageXObject) {
                                val bitmap = xObject.image
                                try {
                                    val png = ByteArrayOutputStream().use { output ->
                                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                                            "Nie udało się zakodować obrazu PDF."
                                        }
                                        output.toByteArray()
                                    }
                                    val id = "pdf-image-$pageNumber-$order"
                                    blocks += ImageDocumentBlock(
                                        id = id,
                                        asset = DocumentImageAsset(
                                            id = id,
                                            fileName = "strona-$pageNumber-obraz-$order.png",
                                            contentType = "image/png",
                                            bytes = png,
                                            pixelWidth = bitmap.width,
                                            pixelHeight = bitmap.height
                                        ),
                                        readingOrder = order,
                                        provenance = BlockProvenance(
                                            origin = BlockOrigin.PDF_IMAGE,
                                            provider = "pdfbox-android",
                                            sourceObjectId = name.name
                                        )
                                    )
                                    order++
                                } finally {
                                    if (!bitmap.isRecycled) bitmap.recycle()
                                }
                            }
                        }
                    }

                    EditablePage(
                        number = pageNumber,
                        widthPoints = page.mediaBox.width,
                        heightPoints = page.mediaBox.height,
                        blocks = blocks
                    )
                }
                return EditableDocument(
                    id = "pdf-${uri.lastPathSegment ?: "import"}",
                    title = displayName?.takeIf { it.isNotBlank() } ?: "Dokument PDF",
                    pages = pages
                )
            }
        }
    }
}
