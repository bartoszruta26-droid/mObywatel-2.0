// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import java.util.Collections

/**
 * Reviewable document-field proposal produced by an assistant workflow.
 *
 * This model deliberately does not write files, mutate a source document or invoke
 * an exporter. It carries provenance and requires an explicit user review of every
 * proposed field before the draft can be marked approved.
 */
enum class DocumentDraftValueOrigin {
    USER_INPUT,
    SELECTED_DOCUMENT,
    AI_SUGGESTION
}

enum class DocumentDraftFieldReview {
    NEEDS_REVIEW,
    USER_CONFIRMED
}

enum class DocumentDraftStatus {
    DRAFT,
    APPROVED
}

data class DocumentDraftField(
    val fieldId: String,
    val label: String,
    val value: String,
    val required: Boolean,
    val origin: DocumentDraftValueOrigin,
    val sourceDocumentId: String? = null,
    val confidence: Float? = null,
    val review: DocumentDraftFieldReview = DocumentDraftFieldReview.NEEDS_REVIEW,
    val maxLength: Int = MAX_VALUE_LENGTH
) {
    override fun toString(): String = "DocumentDraftField(review=$review)"

    init {
        require(IDENTIFIER_PATTERN.matches(fieldId))
        require(label.isNotBlank() && label.length <= MAX_LABEL_LENGTH)
        require(maxLength in 1..MAX_VALUE_LENGTH)
        require(value.length <= maxLength)
        require(sourceDocumentId == null || sourceDocumentId.isNotBlank() && sourceDocumentId.length <= 256)
        require(confidence == null || confidence.isFinite() && confidence in 0f..1f)
        require(
            origin != DocumentDraftValueOrigin.USER_INPUT || confidence == null
        ) {
            "Wartość wpisana przez użytkownika nie może mieć oceny modelu."
        }
        require(
            origin != DocumentDraftValueOrigin.SELECTED_DOCUMENT || sourceDocumentId != null
        ) {
            "Wartość pochodząca z dokumentu musi wskazywać źródło."
        }
    }

    companion object {
        const val MAX_LABEL_LENGTH = 128
        const val MAX_VALUE_LENGTH = 16_384
        private val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

data class DocumentDraft(
    val draftId: String,
    val templateId: String,
    val fields: List<DocumentDraftField>,
    val selectedSourceDocumentIds: Set<String>,
    val status: DocumentDraftStatus = DocumentDraftStatus.DRAFT,
    val approvedAtEpochMillis: Long? = null
) {
    override fun toString(): String = "DocumentDraft(status=$status, fieldCount=${fields.size})"

    init {
        require(IDENTIFIER_PATTERN.matches(draftId))
        require(IDENTIFIER_PATTERN.matches(templateId))
        require(fields.size <= MAX_FIELDS)
        require(fields.map { it.fieldId }.toSet().size == fields.size) {
            "Identyfikatory pól w projekcie muszą być unikalne."
        }
        require(selectedSourceDocumentIds.size <= MAX_SOURCE_DOCUMENTS)
        require(selectedSourceDocumentIds.all { it.isNotBlank() && it.length <= 256 })
        require(fields.filter { it.sourceDocumentId != null }
            .all { it.sourceDocumentId in selectedSourceDocumentIds }) {
            "Pole może odwoływać się wyłącznie do dokumentu wybranego w tej sesji."
        }
        require(
            (status == DocumentDraftStatus.APPROVED) == (approvedAtEpochMillis != null)
        ) {
            "Stan zatwierdzenia i znacznik czasu muszą być spójne."
        }
        require(approvedAtEpochMillis == null || approvedAtEpochMillis >= 0L)
        if (status == DocumentDraftStatus.APPROVED) {
            require(fields.all { it.review == DocumentDraftFieldReview.USER_CONFIRMED })
            require(fields.filter { it.required }.all { it.value.isNotBlank() })
        }
    }

    fun updateFieldValue(fieldId: String, value: String): DocumentDraft {
        check(status == DocumentDraftStatus.DRAFT) { "Zatwierdzony projekt jest niezmienny." }
        val index = fields.indexOfFirst { it.fieldId == fieldId }
        require(index >= 0) { "Nie znaleziono pola projektu." }
        val field = fields[index]
        require(value.length <= field.maxLength) { "Wartość pola przekracza limit długości." }
        val updated = fields.toMutableList()
        updated[index] = field.copy(
            value = value,
            origin = DocumentDraftValueOrigin.USER_INPUT,
            sourceDocumentId = null,
            confidence = null,
            review = DocumentDraftFieldReview.NEEDS_REVIEW
        )
        return copy(fields = updated)
    }

    fun confirmField(fieldId: String, correctedValue: String? = null): DocumentDraft {
        check(status == DocumentDraftStatus.DRAFT) { "Zatwierdzony projekt jest niezmienny." }
        val index = fields.indexOfFirst { it.fieldId == fieldId }
        require(index >= 0) { "Nie znaleziono pola projektu." }
        val updated = fields.toMutableList()
        val field = updated[index]
        require(correctedValue == null || correctedValue.length <= field.maxLength) {
            "Wartość pola przekracza limit długości."
        }
        updated[index] = field.copy(
            value = correctedValue ?: field.value,
            origin = if (correctedValue != null) DocumentDraftValueOrigin.USER_INPUT else field.origin,
            sourceDocumentId = if (correctedValue != null) null else field.sourceDocumentId,
            confidence = if (correctedValue != null) null else field.confidence,
            review = DocumentDraftFieldReview.USER_CONFIRMED
        )
        return copy(fields = updated)
    }

    /** Reopens just this field for review without changing its value or provenance. */
    fun unconfirmField(fieldId: String): DocumentDraft {
        check(status == DocumentDraftStatus.DRAFT) { "Zatwierdzony projekt jest niezmienny." }
        val index = fields.indexOfFirst { it.fieldId == fieldId }
        require(index >= 0) { "Nie znaleziono pola projektu." }
        val field = fields[index]
        if (field.review == DocumentDraftFieldReview.NEEDS_REVIEW) return this
        val updated = fields.toMutableList()
        updated[index] = field.copy(review = DocumentDraftFieldReview.NEEDS_REVIEW)
        return copy(fields = updated)
    }

    /** Marks the reviewed draft approved; it does not save or export a document. */
    fun approve(nowEpochMillis: Long): DocumentDraft {
        check(status == DocumentDraftStatus.DRAFT) { "Projekt został już zatwierdzony." }
        require(nowEpochMillis >= 0L)
        val confirmedFields = Collections.unmodifiableList(ArrayList(fields))
        val confirmedSources = Collections.unmodifiableSet(LinkedHashSet(selectedSourceDocumentIds))
        require(confirmedFields.all { it.review == DocumentDraftFieldReview.USER_CONFIRMED }) {
            "Każde pole wymaga osobnego przeglądu użytkownika."
        }
        require(confirmedFields.filter { it.required }.all { it.value.isNotBlank() }) {
            "Nie wszystkie wymagane pola zostały uzupełnione."
        }
        return copy(
            fields = confirmedFields,
            selectedSourceDocumentIds = confirmedSources,
            status = DocumentDraftStatus.APPROVED,
            approvedAtEpochMillis = nowEpochMillis
        )
    }

    companion object {
        const val MAX_FIELDS = 256
        const val MAX_SOURCE_DOCUMENTS = 64
        private val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}
