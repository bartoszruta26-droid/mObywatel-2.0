// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftField
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftValueOrigin

class OfficialFormDraftAdapterTest {
    private val template = OfficialFormDraftAdapter.template("test_form", listOf("Opis", "Cel"))
    private val draft = DocumentDraft("draft", "test_form", listOf(
        DocumentDraftField("field_1", "Cel", "Wartość testowa", false, DocumentDraftValueOrigin.USER_INPUT)
    ), emptySet())
    private val approved = draft.confirmField("field_1").approve(100L)

    @Test fun diagnosticStringsExposeOnlyReviewStateAndFieldCount() {
        val field = approved.fields.single().copy(sourceDocumentId = "fictional-source")
        val reviewed = approved.copy(fields = listOf(field), selectedSourceDocumentIds = setOf("fictional-source"))
        assertEquals("DocumentDraftField(review=USER_CONFIRMED)", field.toString())
        assertEquals("DocumentDraft(status=APPROVED, fieldCount=1)", reviewed.toString())
    }

    @Test fun approvalSnapshotsCallerOwnedFieldsAndDocumentScope() {
        val fields = draft.confirmField("field_1").fields.toMutableList()
        val sources = mutableSetOf("fictional-source")
        val snapshot = draft.copy(fields = fields, selectedSourceDocumentIds = sources).approve(100L)
        fields[0] = fields[0].copy(value = "Inna wartość")
        sources.clear()
        assertEquals(setOf("fictional-source"), snapshot.selectedSourceDocumentIds)
        assertEquals("Wartość testowa", OfficialFormDraftAdapter.preview(template, emptyMap(), snapshot)["f1"])
    }

    @Test fun mapsOnlyConfirmedFieldsIntoAnIndependentEditorPreview() {
        val original = mapOf("f0" to "Opis testowy", "f1" to "Poprzedni cel", "other" to "X")
        val preview = OfficialFormDraftAdapter.preview(template, original, approved)
        assertEquals(original + ("f1" to "Wartość testowa"), preview)
        assertEquals("Poprzedni cel", original["f1"])
    }

    @Test fun rejectsDraftsForAnotherFormOrChangedFieldOrder() {
        val changed = OfficialFormDraftAdapter.template("test_form", listOf("Cel", "Opis"))
        for (invalid in listOf(changed, template.copy(templateId = "other"))) {
            assertThrows(IllegalArgumentException::class.java) {
                OfficialFormDraftAdapter.preview(invalid, emptyMap(), approved)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            OfficialFormDraftAdapter.preview(template, emptyMap(), draft)
        }
    }

    @Test fun prefillUsesOnlyUniqueSelectedNameFieldsAndSkipsExistingValues() {
        val source = OfficialFormDraftAdapter.template("source", listOf("Imię", "Nazwisko", "Opis", "Imię i nazwisko", "Imię i nazwisko"))
        val target = OfficialFormDraftAdapter.template("target", listOf("Opis", "Nazwisko", "Imię", "Imię i nazwisko"))
        val values = mapOf("f0" to "Ala", "f1" to "Testowa", "f2" to "Testowy opis", "f3" to "A", "f4" to "B")
        val existing = mapOf("f2" to "Anna")
        val proposal = requireNotNull(OfficialFormDraftAdapter.proposeNames(source, values, target, existing))
        assertEquals(listOf("field_1"), proposal.fields.map { it.fieldId })
        assertEquals(setOf("source"), proposal.selectedSourceDocumentIds)
        assertThrows(IllegalArgumentException::class.java) { OfficialFormDraftAdapter.preview(target, existing, proposal) }
        val accepted = proposal.confirmField("field_1").approve(10L)
        assertEquals(existing + ("f1" to "Testowa"), OfficialFormDraftAdapter.preview(target, existing, accepted))
        assertEquals(null, OfficialFormDraftAdapter.proposeNames(target, values, target, emptyMap()))
    }

    @Test fun nameSuggestionsKeepTheTargetLengthLimitDuringReview() {
        val source = OfficialFormDraftAdapter.template("source", listOf("Imię"))
        val originalTarget = OfficialFormDraftAdapter.template("target", listOf("Imię"))
        val target = originalTarget.copy(fields = originalTarget.fields.map { it.copy(maxLength = 3) })
        val proposal = requireNotNull(OfficialFormDraftAdapter.proposeNames(
            source, mapOf("f0" to "Ala"), target, emptyMap()
        ))

        assertEquals("Ala", proposal.fields.single().value)
        assertThrows(IllegalArgumentException::class.java) {
            proposal.updateFieldValue("field_0", "Alicja")
        }
        assertThrows(IllegalArgumentException::class.java) {
            proposal.confirmField("field_0", "Alicja")
        }
        val corrected = proposal.confirmField("field_0", "Ola").approve(10L)
        assertEquals(mapOf("f0" to "Ola"), OfficialFormDraftAdapter.preview(target, emptyMap(), corrected))
    }
}
