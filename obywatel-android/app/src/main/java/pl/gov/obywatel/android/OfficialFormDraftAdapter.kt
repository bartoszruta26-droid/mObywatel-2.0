// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftField
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftValueOrigin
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

    private val personalNameLabels = setOf("Imię", "Nazwisko", "Imię i nazwisko")

    /** Checks whether this source can fill the current editor without creating a draft. */
    fun hasNameProposal(
        source: DocumentDraftTemplate, sourceValues: Map<String, String>,
        target: DocumentDraftTemplate, targetValues: Map<String, String>
    ): Boolean = matchingNameFields(source, sourceValues, target, targetValues).isNotEmpty()

    fun proposeNames(
        source: DocumentDraftTemplate, sourceValues: Map<String, String>,
        target: DocumentDraftTemplate, targetValues: Map<String, String>
    ): DocumentDraft? {
        val proposed = matchingNameFields(source, sourceValues, target, targetValues)
        if (proposed.isEmpty()) return null
        return DocumentDraft(java.util.UUID.randomUUID().toString(), target.templateId, proposed, setOf(source.templateId))
    }

    private fun matchingNameFields(
        source: DocumentDraftTemplate, sourceValues: Map<String, String>,
        target: DocumentDraftTemplate, targetValues: Map<String, String>
    ): List<DocumentDraftField> {
        if (source.templateId == target.templateId) return emptyList()
        return target.fields.mapIndexedNotNull { index, targetField ->
            val label = targetField.label
            if (label !in personalNameLabels || !targetValues["f$index"].isNullOrEmpty() ||
                target.fields.count { it.label == label } != 1
            ) return@mapIndexedNotNull null
            val match = source.fields.withIndex().singleOrNull { it.value.label == label }
                ?: return@mapIndexedNotNull null
            val value = sourceValues["f${match.index}"] ?: return@mapIndexedNotNull null
            if (value.isBlank() || value.length > targetField.maxLength) return@mapIndexedNotNull null
            DocumentDraftField(targetField.fieldId, label, value, targetField.required,
                DocumentDraftValueOrigin.SELECTED_DOCUMENT, sourceDocumentId = source.templateId,
                maxLength = targetField.maxLength)
        }
    }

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
