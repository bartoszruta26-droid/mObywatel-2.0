// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class DocumentDraftUnconfirmTest {
    private fun draft(vararg fields: DocumentDraftField) = DocumentDraft(
        draftId = "draft-1", templateId = "form-1", fields = fields.toList(),
        selectedSourceDocumentIds = setOf("source-1")
    )

    private fun field(
        id: String,
        origin: DocumentDraftValueOrigin,
        value: String = "Jan Kowalski"
    ) = DocumentDraftField(
        fieldId = id, label = id, value = value, required = true, origin = origin,
        sourceDocumentId = if (origin == DocumentDraftValueOrigin.SELECTED_DOCUMENT) "source-1" else null,
        confidence = if (origin == DocumentDraftValueOrigin.AI_SUGGESTION) 0.82f else null
    )

    @Test
    fun reopeningAiFieldRetainsValueConfidenceAndRequiresNewConfirmation() {
        val original = draft(field("name", DocumentDraftValueOrigin.AI_SUGGESTION))
        val confirmed = original.confirmField("name")
        val reopened = confirmed.unconfirmField("name")
        assertEquals(original.fields.single(), reopened.fields.single())
        assertEquals(DocumentDraftFieldReview.USER_CONFIRMED, confirmed.fields.single().review)
        assertThrows(IllegalArgumentException::class.java) { reopened.approve(1L) }
        assertEquals(DocumentDraftStatus.APPROVED, reopened.confirmField("name").approve(1L).status)
    }

    @Test
    fun reopeningDocumentSourcedFieldRetainsSelectedSourceAndValue() {
        val original = draft(field("name", DocumentDraftValueOrigin.SELECTED_DOCUMENT))
        val reopened = original.confirmField("name").unconfirmField("name")
        assertEquals(original.fields.single(), reopened.fields.single())
        assertEquals(setOf("source-1"), reopened.selectedSourceDocumentIds)
    }

    @Test
    fun reopeningCorrectedFieldDoesNotRevertUserInputToAiSuggestion() {
        val corrected = draft(field("name", DocumentDraftValueOrigin.AI_SUGGESTION))
            .confirmField("name", "Anna")
        val reopened = corrected.unconfirmField("name")
        assertEquals("Anna", reopened.fields.single().value)
        assertEquals(DocumentDraftValueOrigin.USER_INPUT, reopened.fields.single().origin)
        assertEquals(null, reopened.fields.single().confidence)
        assertEquals(null, reopened.fields.single().sourceDocumentId)
        assertEquals(DocumentDraftFieldReview.NEEDS_REVIEW, reopened.fields.single().review)
    }

    @Test
    fun reopeningOneFieldKeepsOtherFieldConfirmedAndBlocksApproval() {
        val confirmed = draft(
            field("first", DocumentDraftValueOrigin.AI_SUGGESTION),
            field("second", DocumentDraftValueOrigin.SELECTED_DOCUMENT)
        ).confirmField("first").confirmField("second")
        val reopened = confirmed.unconfirmField("first")
        assertEquals(DocumentDraftFieldReview.NEEDS_REVIEW, reopened.fields[0].review)
        assertEquals(confirmed.fields[1], reopened.fields[1])
        assertThrows(IllegalArgumentException::class.java) { reopened.approve(2L) }
        assertEquals(DocumentDraftStatus.APPROVED, reopened.confirmField("first").approve(2L).status)
    }

    @Test
    fun reopeningAnAlreadyUnconfirmedFieldDoesNotCreateAnotherDraft() {
        val original = draft(field("name", DocumentDraftValueOrigin.AI_SUGGESTION))
        assertSame(original, original.unconfirmField("name"))
    }

    @Test
    fun reopeningRejectsUnknownFieldsAndApprovedDrafts() {
        val confirmed = draft(field("name", DocumentDraftValueOrigin.AI_SUGGESTION))
            .confirmField("name")
        assertThrows(IllegalArgumentException::class.java) { confirmed.unconfirmField("missing") }
        assertEquals(DocumentDraftFieldReview.USER_CONFIRMED, confirmed.fields.single().review)
        val approved = confirmed.approve(3L)
        assertThrows(IllegalStateException::class.java) { approved.unconfirmField("name") }
        assertEquals(DocumentDraftStatus.APPROVED, approved.status)
    }
}
