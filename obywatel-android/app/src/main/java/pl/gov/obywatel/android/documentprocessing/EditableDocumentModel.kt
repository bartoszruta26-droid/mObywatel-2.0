// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

/**
 * Edytowalny, niezależny od formatu eksportu model dokumentu.
 * Współrzędne są znormalizowane względem obszaru strony (0..1).
 */
data class EditableDocument(
    val id: String,
    val title: String,
    val pages: List<EditablePage>,
    val sourceMimeType: String = "application/pdf",
    val languageTag: String = "pl"
) {
    init {
        require(id.isNotBlank())
        require(pages.isNotEmpty())
        require(pages.map { it.number }.distinct().size == pages.size)
    }
}

data class EditablePage(
    val number: Int,
    val widthPoints: Float,
    val heightPoints: Float,
    val blocks: List<DocumentBlock>
) {
    init {
        require(number > 0)
        require(widthPoints > 0f && heightPoints > 0f)
    }
}

sealed interface DocumentBlock {
    val id: String
    val bounds: DocumentBounds?
    val readingOrder: Int
    val provenance: BlockProvenance
}

data class DocumentBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    init {
        require(left in 0f..1f && top in 0f..1f)
        require(right in 0f..1f && bottom in 0f..1f)
        require(left <= right && top <= bottom)
    }

    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * Four normalized corners corresponding to image-local coordinates (0,0), (1,0),
 * (0,1), and (1,1). Unlike DocumentBounds, this retains rotation and skew.
 */
data class DocumentQuadrilateral(
    val p00: PdfNormalizedPoint,
    val p10: PdfNormalizedPoint,
    val p01: PdfNormalizedPoint,
    val p11: PdfNormalizedPoint
)

data class PdfNormalizedPoint(val x: Float, val y: Float) {
    init { require(x.isFinite() && y.isFinite()) }
}

enum class BlockOrigin { PDF_TEXT_LAYER, PDF_IMAGE, OCR, MANUAL, SELECTED_DOCUMENT, AI_ASSISTANT }

/** Stan kontroli jakości bloku niezależny od jego pierwotnego źródła. */
enum class BlockReviewState { UNREVIEWED, NEEDS_REVIEW, CORRECTED, APPROVED }

data class BlockProvenance(
    /** Pierwotne źródło danych; korekta ręczna nie nadpisuje tej informacji. */
    val origin: BlockOrigin,
    val provider: String? = null,
    val confidence: Float? = null,
    val sourceObjectId: String? = null,
    /** Oryginalny odczyt zachowany przy pierwszej ręcznej korekcie. */
    val originalText: String? = null,
    val reviewState: BlockReviewState = BlockReviewState.UNREVIEWED,
    /** Ostatni podmiot, który zmienił treść lub zasób bloku. */
    val lastEditedBy: BlockOrigin? = null
) {
    init {
        require(confidence == null || confidence in 0f..1f)
        require(provider == null || provider.isNotBlank())
        require(sourceObjectId == null || sourceObjectId.isNotBlank())
    }

    fun markCorrected(originalContent: String? = null): BlockProvenance = copy(
        originalText = originalText ?: originalContent,
        reviewState = BlockReviewState.CORRECTED,
        lastEditedBy = BlockOrigin.MANUAL
    )
}

data class TextDocumentBlock(
    override val id: String,
    val text: String,
    val role: TextRole = TextRole.PARAGRAPH,
    override val bounds: DocumentBounds? = null,
    override val readingOrder: Int = 0,
    override val provenance: BlockProvenance = BlockProvenance(BlockOrigin.OCR),
    val bold: Boolean = false,
    val italic: Boolean = false
) : DocumentBlock

enum class TextRole { TITLE, HEADING_1, HEADING_2, PARAGRAPH, LIST_ITEM, CAPTION, HEADER, FOOTER }

data class TableDocumentBlock(
    override val id: String,
    val rows: List<List<TableCell>>,
    override val bounds: DocumentBounds? = null,
    override val readingOrder: Int = 0,
    override val provenance: BlockProvenance = BlockProvenance(BlockOrigin.OCR)
) : DocumentBlock {
    init {
        require(rows.isNotEmpty() && rows.all { it.isNotEmpty() })
        val columns = rows.maxOf { it.size }
        require(rows.all { row -> row.sumOf { it.columnSpan } <= columns })
    }
}

data class TableCell(
    val text: String,
    val columnSpan: Int = 1,
    val isHeader: Boolean = false
) {
    init { require(columnSpan > 0) }
}

data class ImageDocumentBlock(
    override val id: String,
    val asset: DocumentImageAsset,
    override val bounds: DocumentBounds? = null,
    override val readingOrder: Int = 0,
    override val provenance: BlockProvenance = BlockProvenance(BlockOrigin.PDF_IMAGE),
    val alternativeText: String = "",
    val quadrilateral: DocumentQuadrilateral? = null
) : DocumentBlock

data class DocumentImageAsset(
    val id: String,
    val fileName: String,
    val contentType: String,
    val bytes: ByteArray,
    val pixelWidth: Int = 1,
    val pixelHeight: Int = 1
) {
    init {
        require(id.isNotBlank() && fileName.isNotBlank() && bytes.isNotEmpty())
        require(contentType in setOf("image/png", "image/jpeg", "image/gif"))
        require(pixelWidth > 0 && pixelHeight > 0)
    }

    override fun equals(other: Any?): Boolean =
        other is DocumentImageAsset && id == other.id && fileName == other.fileName &&
            contentType == other.contentType && pixelWidth == other.pixelWidth &&
            pixelHeight == other.pixelHeight && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = 31 * (31 * id.hashCode() + pixelWidth) + 31 * pixelHeight + bytes.contentHashCode()
}

/** Operacje edytora są czystymi transformacjami modelu; UI nie modyfikuje źródła PDF. */
object EditableDocumentEditor {
    fun replaceText(document: EditableDocument, blockId: String, text: String): EditableDocument =
        document.mapBlock(blockId) { block ->
            require(block is TextDocumentBlock) { "Wybrany element nie jest blokiem tekstowym." }
            block.copy(text = text, provenance = block.provenance.markCorrected(block.text))
        }

    fun replaceTable(document: EditableDocument, blockId: String, rows: List<List<TableCell>>): EditableDocument =
        document.mapBlock(blockId) { block ->
            require(block is TableDocumentBlock) { "Wybrany element nie jest tabelą." }
            block.copy(
                rows = rows,
                provenance = block.provenance.markCorrected(block.rows.joinToString("\n") { row ->
                    row.joinToString("\t") { cell -> cell.text }
                })
            )
        }

    fun reorder(document: EditableDocument, pageNumber: Int, orderedBlockIds: List<String>): EditableDocument {
        val page = document.pages.firstOrNull { it.number == pageNumber }
            ?: error("Nie znaleziono strony $pageNumber.")
        require(orderedBlockIds.size == page.blocks.size && orderedBlockIds.toSet() == page.blocks.map { it.id }.toSet()) {
            "Nowa kolejność musi zawierać każdy blok dokładnie raz."
        }
        val byId = page.blocks.associateBy { it.id }
        return document.copy(pages = document.pages.map {
            if (it.number == pageNumber) it.copy(
                blocks = orderedBlockIds.mapIndexed { index, id ->
                    when (val block = byId.getValue(id)) {
                        is TextDocumentBlock -> block.copy(readingOrder = index)
                        is TableDocumentBlock -> block.copy(readingOrder = index)
                        is ImageDocumentBlock -> block.copy(readingOrder = index)
                    }
                }
            ) else it
        })
    }

    fun replaceImage(document: EditableDocument, blockId: String, asset: DocumentImageAsset): EditableDocument =
        document.mapBlock(blockId) { block ->
            require(block is ImageDocumentBlock) { "Wybrany element nie jest obrazem." }
            block.copy(asset = asset, provenance = block.provenance.markCorrected())
        }

    /** Review changes the assessment only; it never replaces recognized content or provenance. */
    fun reviewOcrBlock(document: EditableDocument, blockId: String, state: BlockReviewState): EditableDocument {
        require(state == BlockReviewState.APPROVED || state == BlockReviewState.NEEDS_REVIEW)
        return document.mapBlock(blockId) { block ->
            require(block.provenance.origin == BlockOrigin.OCR) { "Wybrany blok nie pochodzi z OCR." }
            val provenance = block.provenance.copy(reviewState = state)
            when (block) {
                is TextDocumentBlock -> block.copy(provenance = provenance)
                is TableDocumentBlock -> block.copy(provenance = provenance)
                is ImageDocumentBlock -> block.copy(provenance = provenance)
            }
        }
    }

    private fun EditableDocument.mapBlock(id: String, transform: (DocumentBlock) -> DocumentBlock): EditableDocument {
        require(pages.any { page -> page.blocks.any { it.id == id } }) { "Nie znaleziono elementu $id." }
        return copy(pages = pages.map { page ->
            page.copy(blocks = page.blocks.map { if (it.id == id) transform(it) else it })
        })
    }
}
