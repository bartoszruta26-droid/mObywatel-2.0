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
import com.tom_roush.pdfbox.text.TextPosition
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
                    val textStripper = PositionedPageTextStripper(
                        pageWidth = page.mediaBox.width,
                        pageHeight = page.mediaBox.height,
                        pageNumber = pageNumber
                    ).apply {
                        startPage = pageNumber
                        endPage = pageNumber
                        sortByPosition = true
                    }
                    textStripper.getText(pdf)

                    val blocks = mutableListOf<DocumentBlock>()
                    blocks += textStripper.blocks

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


/** Captures PDF text fragments with page-relative geometry for layout-aware export. */
private class PositionedPageTextStripper(
    private val pageWidth: Float,
    private val pageHeight: Float,
    private val pageNumber: Int
) : PDFTextStripper() {
    val blocks = mutableListOf<TextDocumentBlock>()

    override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
        val value = text.trim()
        if (value.isEmpty() || textPositions.isEmpty()) return
        val left = textPositions.minOf { it.xDirAdj }.coerceIn(0f, pageWidth)
        val right = textPositions.maxOf { it.xDirAdj + it.widthDirAdj }.coerceIn(left, pageWidth)
        val top = textPositions.minOf { it.yDirAdj - it.heightDir }.coerceIn(0f, pageHeight)
        val bottom = textPositions.maxOf { it.yDirAdj }.coerceIn(top, pageHeight)
        val bounds = if (pageWidth > 0f && pageHeight > 0f) DocumentBounds(
            left = (left / pageWidth).coerceIn(0f, 1f),
            top = (top / pageHeight).coerceIn(0f, 1f),
            right = (right / pageWidth).coerceIn(0f, 1f),
            bottom = (bottom / pageHeight).coerceIn(0f, 1f)
        ) else null
        blocks += TextDocumentBlock(
            id = "pdf-text-$pageNumber-${blocks.size}",
            text = value,
            bounds = bounds,
            readingOrder = blocks.size,
            provenance = BlockProvenance(
                origin = BlockOrigin.PDF_TEXT_LAYER,
                provider = "pdfbox-android"
            )
        )
    }
}
