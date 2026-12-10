// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftFieldReview
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftStatus
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftTemplate
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftTemplateField

class DocumentDraftTemplateLimitsTest {
    private val template = DocumentDraftTemplate(
        "short-form",
        listOf(DocumentDraftTemplateField("code", "Kod", required = true, maxLength = 3))
    )

    private fun parse(fields: String = """[{"fieldId":"code","value":"A"}]""") =
        DocumentDraftProposalParser.parse(
            """{"templateId":"short-form","fields":$fields}""",
            "draft-1", template, emptySet()
        )

    @Test
    fun rejectsUserEditBeyondTheTemplateFieldLimit() {
        val draft = parse()

        assertThrows(IllegalArgumentException::class.java) {
            draft.updateFieldValue("code", "ABCD")
        }
        assertEquals("A", draft.fields.single().value)
    }

    @Test
    fun rejectsConfirmedCorrectionBeyondTheTemplateFieldLimit() {
        val draft = parse()

        assertThrows(IllegalArgumentException::class.java) {
            draft.confirmField("code", "ABCD")
        }
        assertEquals(DocumentDraftFieldReview.NEEDS_REVIEW, draft.fields.single().review)
    }

    @Test
    fun omittedModelFieldStillKeepsTheTemplateLimitForUserInput() {
        val draft = parse("[]")

        assertEquals("", draft.fields.single().value)
        assertThrows(IllegalArgumentException::class.java) {
            draft.updateFieldValue("code", "ABCD")
        }
        assertThrows(IllegalArgumentException::class.java) {
            draft.confirmField("code", "ABCD")
        }
    }

    @Test
    fun acceptsEditsAndCorrectionsAtTheTemplateFieldLimit() {
        val draft = parse()
        val edited = draft.updateFieldValue("code", "ABC")

        assertEquals("ABC", edited.fields.single().value)
        assertEquals(DocumentDraftFieldReview.NEEDS_REVIEW, edited.fields.single().review)
        val approvedEdit = edited.confirmField("code").approve(1L)
        val approvedCorrection = draft.confirmField("code", "XYZ").approve(1L)
        assertEquals(DocumentDraftStatus.APPROVED, approvedEdit.status)
        assertEquals("ABC", approvedEdit.fields.single().value)
        assertEquals(DocumentDraftStatus.APPROVED, approvedCorrection.status)
        assertEquals("XYZ", approvedCorrection.fields.single().value)
    }
}
