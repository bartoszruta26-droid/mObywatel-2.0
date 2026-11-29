// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class EditableDocumentLayoutRegressionTest {
    private fun document(): EditableDocument {
        val bounds = DocumentBounds(0.12f, 0.18f, 0.82f, 0.27f)
        return EditableDocument(
            id = "layout-regression",
            title = "Formularz testowy",
            pages = listOf(
                EditablePage(
                    number = 1,
                    widthPoints = 595f,
                    heightPoints = 842f,
                    blocks = listOf(
                        TextDocumentBlock(
                            id = "heading",
                            text = "Wniosek",
                            role = TextRole.HEADING_1,
                            bounds = bounds,
                            readingOrder = 0,
                            provenance = BlockProvenance(
                                origin = BlockOrigin.PDF_TEXT_LAYER,
                                provider = "pdfbox-android"
                            ),
                            bold = true
                        ),
                        TextDocumentBlock(
                            id = "body",
                            text = "Treść formularza",
                            role = TextRole.PARAGRAPH,
                            bounds = DocumentBounds(0.12f, 0.32f, 0.88f, 0.42f),
                            readingOrder = 1
                        )
                    )
                )
            )
        )
    }

    @Test
    fun replacingTextChangesContentButKeepsRoleGeometryAndFormatting() {
        val original = document()
        val originalHeading = original.pages.single().blocks.first() as TextDocumentBlock

        val edited = EditableDocumentEditor.replaceText(
            original,
            blockId = "heading",
            text = "Wniosek o wydanie zaświadczenia"
        )
        val editedHeading = edited.pages.single().blocks.first() as TextDocumentBlock

        assertEquals("Wniosek", originalHeading.text)
        assertEquals("Wniosek o wydanie zaświadczenia", editedHeading.text)
        assertEquals(originalHeading.role, editedHeading.role)
        assertEquals(originalHeading.bounds, editedHeading.bounds)
        assertEquals(originalHeading.bold, editedHeading.bold)
        assertEquals(originalHeading.italic, editedHeading.italic)
        assertEquals(BlockOrigin.PDF_TEXT_LAYER, editedHeading.provenance.origin)
        assertEquals(BlockReviewState.CORRECTED, editedHeading.provenance.reviewState)
        assertEquals(BlockOrigin.MANUAL, editedHeading.provenance.lastEditedBy)
        assertNotEquals(originalHeading.provenance, editedHeading.provenance)
    }

    @Test
    fun reorderingBlocksChangesReadingOrderWithoutMovingTheirSourceGeometry() {
        val original = document()
        val originalBounds = original.pages.single().blocks.associate { it.id to it.bounds }

        val reordered = EditableDocumentEditor.reorder(
            original,
            pageNumber = 1,
            orderedBlockIds = listOf("body", "heading")
        )
        val blocks = reordered.pages.single().blocks

        assertEquals(listOf("body", "heading"), blocks.map { it.id })
        assertEquals(listOf(0, 1), blocks.map { it.readingOrder })
        assertEquals(originalBounds, blocks.associate { it.id to it.bounds })
    }

    @Test
    fun replacingTableDoesNotMutateOtherPagesOrOriginalDocument() {
        val firstPage = document().pages.single()
        val secondPage = EditablePage(
            number = 2,
            widthPoints = 595f,
            heightPoints = 842f,
            blocks = listOf(
                TextDocumentBlock(
                    id = "page-two",
                    text = "Druga strona",
                    bounds = DocumentBounds(0.1f, 0.1f, 0.9f, 0.2f)
                )
            )
        )
        val table = TableDocumentBlock(
            id = "table",
            rows = listOf(listOf(TableCell("Oryginalna wartość"))),
            bounds = DocumentBounds(0.1f, 0.5f, 0.9f, 0.7f)
        )
        val original = EditableDocument(
            id = "multi-page",
            title = "Dokument wielostronicowy",
            pages = listOf(firstPage.copy(blocks = firstPage.blocks + table), secondPage)
        )

        val edited = EditableDocumentEditor.replaceTable(
            original,
            blockId = "table",
            rows = listOf(listOf(TableCell("Skorygowana wartość")))
        )

        val originalTable = original.pages.first().blocks.last() as TableDocumentBlock
        val editedTable = edited.pages.first().blocks.last() as TableDocumentBlock
        assertEquals("Oryginalna wartość", originalTable.rows.single().single().text)
        assertEquals("Skorygowana wartość", editedTable.rows.single().single().text)
        assertEquals(secondPage, edited.pages[1])
        assertEquals(BlockOrigin.OCR, editedTable.provenance.origin)
        assertEquals(BlockReviewState.CORRECTED, editedTable.provenance.reviewState)
        assertEquals(BlockOrigin.MANUAL, editedTable.provenance.lastEditedBy)
    }
}
