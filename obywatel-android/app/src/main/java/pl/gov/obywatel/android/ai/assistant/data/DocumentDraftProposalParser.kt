// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.json.JSONException
import org.json.JSONObject
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftField
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftTemplate
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftValueOrigin
import pl.gov.obywatel.android.ai.catalog.ModelManifestException
import pl.gov.obywatel.android.ai.catalog.StrictJsonObjectDecoder
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

class DocumentDraftProposalException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

/**
 * Parses untrusted structured output from an LLM against an application-owned template.
 * Model output can propose values only; it cannot mark fields reviewed or approved.
 */
object DocumentDraftProposalParser {
    const val MAX_PROPOSAL_BYTES = 128 * 1024
    const val MAX_PROPOSED_FIELDS = 256

    fun parse(
        json: String,
        draftId: String,
        template: DocumentDraftTemplate,
        selectedSourceDocumentIds: Set<String>
    ): DocumentDraft {
        if (json.length > MAX_PROPOSAL_BYTES) {
            throw DocumentDraftProposalException("Odpowiedź asystenta przekracza limit rozmiaru.")
        }
        val encoded = try {
            Charsets.UTF_8.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(json))
        } catch (_: CharacterCodingException) {
            throw DocumentDraftProposalException("Nieprawidłowy format odpowiedzi asystenta.")
        }
        if (encoded.remaining() > MAX_PROPOSAL_BYTES) {
            throw DocumentDraftProposalException("Odpowiedź asystenta przekracza limit rozmiaru.")
        }
        val bytes = ByteArray(encoded.remaining())
        encoded.get(bytes)
        if (selectedSourceDocumentIds.size > DocumentDraft.MAX_SOURCE_DOCUMENTS ||
            selectedSourceDocumentIds.any { it.isBlank() || it.length > 256 }
        ) {
            throw DocumentDraftProposalException("Nieprawidłowy zakres wybranych dokumentów.")
        }

        try {
            val root = StrictJsonObjectDecoder.decodeObject(bytes, MAX_PROPOSAL_BYTES, "propozycja pól dokumentu")
            requireOnlyKeys(root, setOf("templateId", "fields"))
            val responseTemplateId = root.requiredString("templateId")
            if (responseTemplateId != template.templateId) {
                throw DocumentDraftProposalException("Odpowiedź dotyczy innego szablonu dokumentu.")
            }
            val array = root.getJSONArray("fields")
            if (array.length() > MAX_PROPOSED_FIELDS) {
                throw DocumentDraftProposalException("Odpowiedź zawiera zbyt wiele pól.")
            }

            val proposed = LinkedHashMap<String, ProposedValue>()
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                requireOnlyKeys(item, setOf("fieldId", "value", "sourceDocumentId", "confidence"))
                val fieldId = item.requiredString("fieldId")
                val templateField = template.fields.singleOrNull { it.fieldId == fieldId }
                    ?: throw DocumentDraftProposalException("Model zwrócił pole spoza wybranego szablonu.")
                val value = item.requiredStringAllowEmpty("value")
                if (value.length > templateField.maxLength) {
                    throw DocumentDraftProposalException("Wartość pola '$fieldId' przekracza limit długości.")
                }
                val sourceId = item.optionalString("sourceDocumentId")
                if (sourceId != null && sourceId !in selectedSourceDocumentIds) {
                    throw DocumentDraftProposalException("Pole '$fieldId' wskazuje dokument spoza wybranego zakresu.")
                }
                val confidence = item.optionalNumber("confidence")
                if (confidence != null && (!confidence.isFinite() || confidence !in 0.0..1.0)) {
                    throw DocumentDraftProposalException("Nieprawidłowa wartość pewności dla pola '$fieldId'.")
                }
                if (proposed.put(fieldId, ProposedValue(value, sourceId, confidence?.toFloat())) != null) {
                    throw DocumentDraftProposalException("Odpowiedź zawiera powtórzone pole '$fieldId'.")
                }
            }

            val fields = template.fields.map { field ->
                val value = proposed[field.fieldId]
                DocumentDraftField(
                    fieldId = field.fieldId,
                    label = field.label,
                    value = value?.value.orEmpty(),
                    required = field.required,
                    origin = DocumentDraftValueOrigin.AI_SUGGESTION,
                    sourceDocumentId = value?.sourceDocumentId,
                    confidence = value?.confidence,
                    maxLength = field.maxLength
                )
            }
            return DocumentDraft(
                draftId = draftId,
                templateId = template.templateId,
                fields = fields,
                selectedSourceDocumentIds = selectedSourceDocumentIds
            )
        } catch (failure: DocumentDraftProposalException) {
            throw failure
        } catch (_: ModelManifestException) {
            // Strict decoder diagnostics must not expose generated document content either.
            throw DocumentDraftProposalException("Nieprawidłowy format odpowiedzi asystenta.")
        } catch (_: JSONException) {
            // JSON parser diagnostics may include the input and proposed field values.
            throw DocumentDraftProposalException("Nieprawidłowy format odpowiedzi asystenta.")
        } catch (_: IllegalArgumentException) {
            throw DocumentDraftProposalException("Nieprawidłowa propozycja pól dokumentu.")
        }
    }

    private data class ProposedValue(
        val value: String,
        val sourceDocumentId: String?,
        val confidence: Float?
    )

    private fun JSONObject.requiredString(key: String): String =
        (opt(key) as? String)?.takeIf { it.isNotBlank() }
            ?: throw DocumentDraftProposalException("Brak poprawnego pola '$key'.")

    private fun JSONObject.requiredStringAllowEmpty(key: String): String =
        (opt(key) as? String)
            ?: throw DocumentDraftProposalException("Pole '$key' musi być tekstem.")

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return opt(key) as? String
            ?: throw DocumentDraftProposalException("Pole '$key' musi być tekstem.")
    }

    private fun JSONObject.optionalNumber(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return (opt(key) as? Number)?.toDouble()
            ?: throw DocumentDraftProposalException("Pole '$key' musi być liczbą.")
    }

    private fun requireOnlyKeys(json: JSONObject, allowed: Set<String>) {
        val keys = buildSet {
            val iterator = json.keys()
            while (iterator.hasNext()) add(iterator.next())
        }
        if (!keys.containsAll(allowed.filter { it == "templateId" || it == "fields" })) {
            throw DocumentDraftProposalException("Brak wymaganych pól odpowiedzi.")
        }
        if (!allowed.containsAll(keys)) {
            throw DocumentDraftProposalException("Odpowiedź zawiera nieznane pola.")
        }
    }
}
