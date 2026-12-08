// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditableDocumentReviewProvenanceTest {
    @Test
    fun manualTextCorrectionKeepsOriginalOcrEvidence() {
        val originalProvenance = BlockProvenance(
            origin = BlockOrigin.OCR,
            provider = "PP-OCRv6",
            confidence = 0.72f,
            sourceObjectId = "page-1-block-4"
        )
        val document = documentWith(
            TextDocumentBlock(
                id = "text-1",
                text = "Zażółć gesla jazn",
                readingOrder = 0,
                provenance = originalProvenance
            )
        )

        val corrected = EditableDocumentEditor.replaceText(document, "text-1", "Zażółć gęślą jaźń")
        val block = corrected.pages.single().blocks.single() as TextDocumentBlock

        assertEquals("Zażółć gęślą jaźń", block.text)
        assertEquals("Zażółć gesla jazn", block.provenance.originalText)
        assertEquals(BlockOrigin.OCR, block.provenance.origin)
        assertEquals("PP-OCRv6", block.provenance.provider)
        assertEquals(0.72f, block.provenance.confidence!!, 0.001f)
        assertEquals("page-1-block-4", block.provenance.sourceObjectId)
        assertEquals(BlockReviewState.CORRECTED, block.provenance.reviewState)
        assertEquals(BlockOrigin.MANUAL, block.provenance.lastEditedBy)
    }

    @Test
    fun repeatedCorrectionDoesNotReplaceFirstOriginalText() {
        val document = documentWith(
            TextDocumentBlock(
                id = "text-1",
                text = "Oryginalny OCR",
                readingOrder = 0,
                provenance = BlockProvenance(BlockOrigin.OCR, provider = "ML Kit")
            )
        )

        val first = EditableDocumentEditor.replaceText(document, "text-1", "Pierwsza korekta")
        val second = EditableDocumentEditor.replaceText(first, "text-1", "Druga korekta")
        val block = second.pages.single().blocks.single() as TextDocumentBlock

        assertEquals("Druga korekta", block.text)
        assertEquals("Oryginalny OCR", block.provenance.originalText)
        assertEquals(BlockReviewState.CORRECTED, block.provenance.reviewState)
    }

    @Test
    fun manualTableCorrectionKeepsOcrOriginAndOriginalCells() {
        val table = TableDocumentBlock(
            id = "table-1",
            rows = listOf(listOf(TableCell("Wiek"), TableCell("3S"))),
            readingOrder = 0,
            provenance = BlockProvenance(BlockOrigin.OCR, provider = "PP-OCRv6", confidence = 0.81f)
        )
        val document = documentWith(table)

        val corrected = EditableDocumentEditor.replaceTable(
            document,
            "table-1",
            listOf(listOf(TableCell("Wiek"), TableCell("35")))
        )
        val block = corrected.pages.single().blocks.single() as TableDocumentBlock

        assertEquals("Wiek\t3S", block.provenance.originalText)
        assertEquals(BlockOrigin.OCR, block.provenance.origin)
        assertEquals("PP-OCRv6", block.provenance.provider)
        assertEquals(BlockReviewState.CORRECTED, block.provenance.reviewState)
        assertEquals("35", block.rows.single()[1].text)
    }

    @Test
    fun reviewOcrBlockPreservesOriginalTextAndProvenance() {
        val document = documentWith(TextDocumentBlock("text-1", "Pierwotny OCR",
            provenance = BlockProvenance(BlockOrigin.OCR, provider = "ML Kit", confidence = 0.75f)))
        val corrected = EditableDocumentEditor.replaceText(document, "text-1", "Poprawiony tekst")
        val approved = EditableDocumentEditor.reviewOcrBlock(corrected, "text-1", BlockReviewState.APPROVED)
        val block = approved.pages.single().blocks.single() as TextDocumentBlock
        assertEquals("Poprawiony tekst", block.text)
        assertEquals("Pierwotny OCR", block.provenance.originalText)
        assertEquals(BlockOrigin.OCR, block.provenance.origin)
        assertEquals(BlockOrigin.MANUAL, block.provenance.lastEditedBy)
        assertEquals("ML Kit", block.provenance.provider)
        assertEquals(0.75f, block.provenance.confidence!!, 0.001f)
        assertEquals(BlockReviewState.APPROVED, block.provenance.reviewState)
        val flagged = EditableDocumentEditor.reviewOcrBlock(approved, "text-1", BlockReviewState.NEEDS_REVIEW)
        assertEquals(BlockReviewState.NEEDS_REVIEW, flagged.pages.single().blocks.single().provenance.reviewState)
        assertEquals(BlockReviewState.CORRECTED, corrected.pages.single().blocks.single().provenance.reviewState)
    }

    @Test(expected = IllegalArgumentException::class)
    fun reviewRejectsNonOcrBlock() {
        val document = documentWith(TextDocumentBlock("manual", "Tekst",
            provenance = BlockProvenance(BlockOrigin.MANUAL)))
        EditableDocumentEditor.reviewOcrBlock(document, "manual", BlockReviewState.APPROVED)
    }

    @Test(expected = IllegalArgumentException::class)
    fun reviewCannotFabricateCorrectionState() {
        val document = documentWith(TextDocumentBlock("text-1", "OCR"))
        EditableDocumentEditor.reviewOcrBlock(document, "text-1", BlockReviewState.CORRECTED)
    }

    private fun documentWith(block: DocumentBlock) = EditableDocument(
        id = "doc-1",
        title = "Dokument testowy",
        pages = listOf(
            EditablePage(
                number = 1,
                widthPoints = 595f,
                heightPoints = 842f,
                blocks = listOf(block)
            )
        )
    )
}
