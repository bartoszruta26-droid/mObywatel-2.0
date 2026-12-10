// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentDraftTest {
    private fun suggestion(
        id: String,
        value: String,
        required: Boolean = true,
        sourceId: String? = null,
        maxLength: Int = DocumentDraftField.MAX_VALUE_LENGTH
    ) = DocumentDraftField(
        fieldId = id,
        label = id,
        value = value,
        required = required,
        origin = if (sourceId == null) {
            DocumentDraftValueOrigin.AI_SUGGESTION
        } else {
            DocumentDraftValueOrigin.SELECTED_DOCUMENT
        },
        sourceDocumentId = sourceId,
        confidence = if (sourceId == null) 0.82f else null,
        maxLength = maxLength
    )

    private fun draft(fields: List<DocumentDraftField>) = DocumentDraft(
        draftId = "draft-1",
        templateId = "medical-certificate",
        fields = fields,
        selectedSourceDocumentIds = setOf("source-1")
    )

    @Test
    fun aiSuggestionsStartUnreviewedAndRetainTheirOriginAfterUserConfirmation() {
        val proposal = draft(listOf(suggestion("patient-name", "Jan Kowalski")))
        assertEquals(DocumentDraftFieldReview.NEEDS_REVIEW, proposal.fields.single().review)
        val confirmed = proposal.confirmField("patient-name")
        assertEquals(DocumentDraftValueOrigin.AI_SUGGESTION, confirmed.fields.single().origin)
        assertEquals(DocumentDraftFieldReview.USER_CONFIRMED, confirmed.fields.single().review)
    }

    @Test
    fun sourceDerivedValuesMustReferToUserSelectedDocument() {
        assertThrows(IllegalArgumentException::class.java) {
            draft(listOf(suggestion("patient-name", "Jan Kowalski", sourceId = "other-document")))
        }
    }

    @Test
    fun everyFieldMustBeReviewedBeforeApproval() {
        val proposal = draft(
            listOf(
                suggestion("patient-name", "Jan Kowalski"),
                suggestion("diagnosis", "Do weryfikacji")
            )
        ).confirmField("patient-name")

        assertThrows(IllegalArgumentException::class.java) {
            proposal.approve(1_800_000_000_000L)
        }
    }

    @Test
    fun requiredEmptyFieldPreventsApproval() {
        val proposal = draft(
            listOf(
                suggestion("patient-name", ""),
                suggestion("diagnosis", "Rozpoznanie")
            )
        ).confirmField("patient-name").confirmField("diagnosis")

        assertThrows(IllegalArgumentException::class.java) {
            proposal.approve(1_800_000_000_000L)
        }
    }

    @Test
    fun userCanCorrectAFieldAndApproveOnlyAfterReviewingAllFields() {
        val proposal = draft(
            listOf(
                suggestion("patient-name", "Jan Kowalski"),
                suggestion("diagnosis", "Propozycja AI")
            )
        ).confirmField("patient-name", "Jan Nowak")
            .confirmField("diagnosis", "Rozpoznanie potwierdzone przez użytkownika")

        val approved = proposal.approve(1_800_000_000_000L)

        assertEquals(DocumentDraftStatus.APPROVED, approved.status)
        assertEquals("Jan Nowak", approved.fields.first().value)
        assertEquals(DocumentDraftValueOrigin.USER_INPUT, approved.fields.first().origin)
        assertEquals(1_800_000_000_000L, approved.approvedAtEpochMillis)
    }

    @Test
    fun approvedDraftIsImmutableThroughDomainOperations() {
        val approved = draft(listOf(suggestion("patient-name", "Jan Kowalski")))
            .confirmField("patient-name")
            .approve(1_800_000_000_000L)

        assertThrows(IllegalStateException::class.java) {
            approved.confirmField("patient-name", "Inna osoba")
        }
    }

    @Test
    fun selectedDocumentReferencesAreRetainedAsProvenance() {
        val selectedValue = suggestion("patient-name", "Jan Kowalski", sourceId = "source-1")
        val result = draft(listOf(selectedValue)).confirmField("patient-name")

        assertEquals("source-1", result.fields.single().sourceDocumentId)
        assertTrue(result.fields.single().review == DocumentDraftFieldReview.USER_CONFIRMED)
    }

    @Test
    fun duplicateFieldIdsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            draft(listOf(suggestion("name", "A"), suggestion("name", "B")))
        }
    }
    @Test
    fun editingAFieldRequiresASeparateConfirmationAction() {
        val proposal = draft(listOf(suggestion("patient-name", "Jan Kowalski")))
            .updateFieldValue("patient-name", "Jan Nowak")

        assertEquals("Jan Nowak", proposal.fields.single().value)
        assertEquals(DocumentDraftValueOrigin.USER_INPUT, proposal.fields.single().origin)
        assertEquals(DocumentDraftFieldReview.NEEDS_REVIEW, proposal.fields.single().review)

        val confirmed = proposal.confirmField("patient-name")
        assertEquals(DocumentDraftFieldReview.USER_CONFIRMED, confirmed.fields.single().review)
        assertEquals(
            DocumentDraftStatus.APPROVED,
            confirmed.approve(1_800_000_000_000L).status
        )
    }

    @Test
    fun fieldLengthLimitKeepsTheGlobalDefaultAndRejectsInvalidConstruction() {
        val defaultField = suggestion("code", "A".repeat(DocumentDraftField.MAX_VALUE_LENGTH))
        assertEquals(DocumentDraftField.MAX_VALUE_LENGTH, defaultField.maxLength)
        for (invalidLimit in listOf(0, DocumentDraftField.MAX_VALUE_LENGTH + 1)) {
            assertThrows(IllegalArgumentException::class.java) {
                suggestion("code", "A", maxLength = invalidLimit)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            suggestion("code", "ABCD", maxLength = 3)
        }
    }

    @Test
    fun fieldCopiesKeepTheLimitAndRejectInconsistentValues() {
        val field = suggestion("code", "ABC", maxLength = 3)
        assertEquals(3, field.copy(value = "AB").maxLength)
        assertThrows(IllegalArgumentException::class.java) {
            field.copy(value = "ABCD")
        }
        assertThrows(IllegalArgumentException::class.java) {
            field.copy(maxLength = 2)
        }
    }
}
