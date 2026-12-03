// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.documentprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftField
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftFieldReview
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftValueOrigin

class AssistantDocumentDraftApplierTest {
    private fun sourceDocument() = EditableDocument(
        id = "document-1",
        title = "Formularz",
        pages = listOf(
            EditablePage(
                number = 1,
                widthPoints = 595f,
                heightPoints = 842f,
                blocks = listOf(
                    TextDocumentBlock(
                        id = "patient-name-block",
                        text = "Puste pole",
                        provenance = BlockProvenance(BlockOrigin.PDF_TEXT_LAYER)
                    ),
                    TextDocumentBlock(id = "notes-block", text = "Uwagi bez zmian")
                )
            )
        )
    )

    private fun approvedDraft(): DocumentDraft {
        val field = DocumentDraftField(
            fieldId = "patient-name",
            label = "Imię i nazwisko",
            value = "Jan Kowalski",
            required = true,
            origin = DocumentDraftValueOrigin.AI_SUGGESTION,
            confidence = 0.91f
        )
        return DocumentDraft(
            draftId = "draft-1",
            templateId = "medical-form",
            fields = listOf(field.copy(review = DocumentDraftFieldReview.NEEDS_REVIEW)),
            selectedSourceDocumentIds = emptySet()
        ).confirmField("patient-name").approve(1_800_000_000_000L)
    }

    @Test
    fun appliesOnlyApprovedDraftAndPreservesOriginalTextAndProvenance() {
        val result = AssistantDocumentDraftApplier.apply(
            approvedDraft(),
            sourceDocument(),
            mapOf("patient-name" to "patient-name-block")
        )
        val updated = result.pages.single().blocks.filterIsInstance<TextDocumentBlock>()
            .first { it.id == "patient-name-block" }

        assertEquals("Jan Kowalski", updated.text)
        assertEquals("Puste pole", updated.provenance.originalText)
        assertEquals(BlockOrigin.AI_ASSISTANT, updated.provenance.origin)
        assertEquals(BlockOrigin.MANUAL, updated.provenance.lastEditedBy)
        assertEquals(BlockReviewState.APPROVED, updated.provenance.reviewState)
        assertEquals(0.91f, updated.provenance.confidence)
    }

    @Test
    fun leavesUnmappedDocumentBlocksUnchanged() {
        val result = AssistantDocumentDraftApplier.apply(
            approvedDraft(),
            sourceDocument(),
            mapOf("patient-name" to "patient-name-block")
        )
        val notes = result.pages.single().blocks.filterIsInstance<TextDocumentBlock>()
            .first { it.id == "notes-block" }

        assertEquals("Uwagi bez zmian", notes.text)
    }

    @Test
    fun rejectsADestinationIdRepeatedOnAnotherPageBeforeApplyingAnyField() {
        val original = sourceDocument()
        val page = original.pages.single()
        val document = original.copy(pages = listOf(page, page.copy(number = 2)))
        assertThrows(IllegalArgumentException::class.java) {
            AssistantDocumentDraftApplier.apply(approvedDraft(), document,
                mapOf("patient-name" to "patient-name-block"))
        }
        for (sourcePage in document.pages) {
            assertEquals("Puste pole", (sourcePage.blocks.first() as TextDocumentBlock).text)
        }
    }

    @Test
    fun refusesUnreviewedDraft() {
        val unreviewed = DocumentDraft(
            draftId = "draft-2",
            templateId = "medical-form",
            fields = listOf(
                DocumentDraftField(
                    fieldId = "patient-name",
                    label = "Imię i nazwisko",
                    value = "Propozycja AI",
                    required = true,
                    origin = DocumentDraftValueOrigin.AI_SUGGESTION,
                    confidence = 0.9f
                )
            ),
            selectedSourceDocumentIds = emptySet()
        )

        assertThrows(IllegalArgumentException::class.java) {
            AssistantDocumentDraftApplier.apply(
                unreviewed,
                sourceDocument(),
                mapOf("patient-name" to "patient-name-block")
            )
        }
    }

    @Test
    fun refusesIncompleteOrAmbiguousFieldMapping() {
        assertThrows(IllegalArgumentException::class.java) {
            AssistantDocumentDraftApplier.apply(
                approvedDraft(),
                sourceDocument(),
                emptyMap()
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            AssistantDocumentDraftApplier.apply(
                approvedDraft(),
                sourceDocument(),
                mapOf("patient-name" to "missing-block")
            )
        }
    }

    @Test
    fun userCorrectedFieldIsMarkedAsManualOrigin() {
        val draft = DocumentDraft(
            draftId = "draft-3",
            templateId = "medical-form",
            fields = listOf(
                DocumentDraftField(
                    fieldId = "patient-name",
                    label = "Imię i nazwisko",
                    value = "Wartość AI",
                    required = true,
                    origin = DocumentDraftValueOrigin.AI_SUGGESTION,
                    confidence = 0.8f
                )
            ),
            selectedSourceDocumentIds = emptySet()
        ).confirmField("patient-name", "Wartość poprawiona przez użytkownika")
            .approve(1_800_000_000_000L)

        val result = AssistantDocumentDraftApplier.apply(
            draft,
            sourceDocument(),
            mapOf("patient-name" to "patient-name-block")
        )
        val block = result.pages.single().blocks.filterIsInstance<TextDocumentBlock>().first()

        assertEquals("Wartość poprawiona przez użytkownika", block.text)
        assertEquals(BlockOrigin.MANUAL, block.provenance.origin)
        assertTrue(block.provenance.lastEditedBy == BlockOrigin.MANUAL)
    }
}
