// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.documentprocessing

import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftStatus
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftValueOrigin

/**
 * Applies a user-approved assistant draft to an editable document copy.
 *
 * The caller must provide an explicit field-to-text-block mapping from the selected
 * template. This function never writes a file or mutates the source document.
 */
object AssistantDocumentDraftApplier {
    fun apply(
        draft: DocumentDraft,
        document: EditableDocument,
        fieldToBlockId: Map<String, String>
    ): EditableDocument {
        require(draft.status == DocumentDraftStatus.APPROVED) {
            "Projekt AI musi zostać zatwierdzony przez użytkownika przed zastosowaniem."
        }
        val fieldsById = draft.fields.associateBy { it.fieldId }
        require(fieldToBlockId.keys == fieldsById.keys) {
            "Mapowanie musi obejmować dokładnie wszystkie pola zatwierdzonego projektu."
        }
        require(fieldToBlockId.values.toSet().size == fieldToBlockId.size) {
            "Dwa pola nie mogą nadpisywać tego samego bloku tekstowego."
        }

        val pendingTargets = fieldToBlockId.values.toMutableSet()
        val targetIds = pendingTargets.toSet()
        for (page in document.pages) {
            for (block in page.blocks) {
                if (block.id !in targetIds) continue
                require(block is TextDocumentBlock && pendingTargets.remove(block.id)) {
                    "Każde pole musi wskazywać dokładnie jeden blok tekstowy w dokumencie."
                }
            }
        }
        require(pendingTargets.isEmpty()) { "Nie znaleziono bloku docelowego pola." }

        val fieldsByBlockId = fieldToBlockId.entries.associate { (fieldId, blockId) ->
            blockId to fieldsById.getValue(fieldId)
        }
        return document.copy(
            pages = document.pages.map { page ->
                page.copy(
                    blocks = page.blocks.map { block ->
                        val field = fieldsByBlockId[block.id]
                        if (field == null) {
                            block
                        } else {
                            val textBlock = block as TextDocumentBlock
                            val origin = when (field.origin) {
                                DocumentDraftValueOrigin.USER_INPUT -> BlockOrigin.MANUAL
                                DocumentDraftValueOrigin.SELECTED_DOCUMENT -> BlockOrigin.SELECTED_DOCUMENT
                                DocumentDraftValueOrigin.AI_SUGGESTION -> BlockOrigin.AI_ASSISTANT
                            }
                            textBlock.copy(
                                text = field.value,
                                provenance = textBlock.provenance.copy(
                                    origin = origin,
                                    provider = if (field.origin == DocumentDraftValueOrigin.AI_SUGGESTION) {
                                        "assistant"
                                    } else {
                                        textBlock.provenance.provider
                                    },
                                    confidence = field.confidence,
                                    sourceObjectId = field.sourceDocumentId,
                                    originalText = textBlock.provenance.originalText ?: textBlock.text,
                                    reviewState = BlockReviewState.APPROVED,
                                    lastEditedBy = BlockOrigin.MANUAL
                                )
                            )
                        }
                    }
                )
            }
        )
    }
}
