// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

data class DocumentDraftTemplateField(
    val fieldId: String,
    val label: String,
    val required: Boolean = false,
    val maxLength: Int = DocumentDraftField.MAX_VALUE_LENGTH
) {
    init {
        require(IDENTIFIER_PATTERN.matches(fieldId))
        require(label.isNotBlank() && label.length <= DocumentDraftField.MAX_LABEL_LENGTH)
        require(maxLength in 1..DocumentDraftField.MAX_VALUE_LENGTH)
    }

    private companion object {
        val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

data class DocumentDraftTemplate(
    val templateId: String,
    val fields: List<DocumentDraftTemplateField>
) {
    init {
        require(IDENTIFIER_PATTERN.matches(templateId))
        require(fields.isNotEmpty() && fields.size <= DocumentDraft.MAX_FIELDS)
        require(fields.map { it.fieldId }.toSet().size == fields.size)
    }

    companion object {
        private val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}
