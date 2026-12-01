// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftFieldReview
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftStatus
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftTemplate
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftTemplateField

/** Uses the labels resolved for the open editor, including its content overrides. */
internal object OfficialFormDraftAdapter {
    fun template(documentId: String, resolvedLabels: List<String>): DocumentDraftTemplate =
        DocumentDraftTemplate(documentId, resolvedLabels.mapIndexed { index, label ->
            DocumentDraftTemplateField("field_$index", label)
        })

    /** Returns an editable preview. The caller retains the original record and decides on saving. */
    fun preview(
        currentTemplate: DocumentDraftTemplate,
        currentValues: Map<String, String>,
        draft: DocumentDraft
    ): Map<String, String> {
        require(draft.status == DocumentDraftStatus.APPROVED && draft.templateId == currentTemplate.templateId)
        val fields = draft.fields.associateBy { it.fieldId }
        require(fields.size == draft.fields.size && fields.isNotEmpty())
        val result = currentValues.toMutableMap()
        var matched = 0
        currentTemplate.fields.forEachIndexed { index, definition ->
            require(definition.fieldId == "field_$index")
            val field = fields[definition.fieldId] ?: return@forEachIndexed
            require(field.label == definition.label && field.review == DocumentDraftFieldReview.USER_CONFIRMED)
            require(field.value.length <= definition.maxLength && (!definition.required || field.value.isNotBlank()))
            result["f$index"] = field.value
            matched++
        }
        require(matched == fields.size)
        return result
    }
}
