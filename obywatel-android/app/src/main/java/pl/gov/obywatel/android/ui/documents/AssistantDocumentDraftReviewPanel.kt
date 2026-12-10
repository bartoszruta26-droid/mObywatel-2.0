// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ui.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftFieldReview
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftStatus
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftValueOrigin

/**
 * Human review panel for assistant-generated document fields.
 * The host owns draft state and the final export destination. This panel never writes files.
 */
@Composable
internal fun AssistantDocumentDraftReviewPanel(
    draft: DocumentDraft,
    nowEpochMillis: Long,
    onDraftChanged: (DocumentDraft) -> Unit,
    onApproved: (DocumentDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val canApprove = draft.status == DocumentDraftStatus.DRAFT &&
        draft.fields.all { it.review == DocumentDraftFieldReview.USER_CONFIRMED } &&
        draft.fields.filter { it.required }.all { it.value.isNotBlank() }

    Column(
        modifier = modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Projekt dokumentu — weryfikacja pól", style = MaterialTheme.typography.titleMedium)
        Text(
            "Sprawdź każdą proponowaną wartość. Zatwierdzenie projektu nie zapisuje pliku.",
            style = MaterialTheme.typography.bodySmall
        )
        draft.fields.forEach { field ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    buildString {
                        append(field.label)
                        if (field.required) append(" · wymagane")
                    },
                    style = MaterialTheme.typography.labelLarge
                )
                OutlinedTextField(
                    value = field.value,
                    onValueChange = { value ->
                        if (value.length <= field.maxLength) {
                            onDraftChanged(draft.updateFieldValue(field.fieldId, value))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = draft.status == DocumentDraftStatus.DRAFT,
                    minLines = 1,
                    label = { Text("Wartość") }
                )
                Text(
                    when (field.origin) {
                        DocumentDraftValueOrigin.USER_INPUT -> "Pochodzenie: wpisane przez użytkownika"
                        DocumentDraftValueOrigin.SELECTED_DOCUMENT ->
                            "Wybrany dokument źródłowy: ${field.sourceDocumentId} (źródło wymaga weryfikacji)"
                        DocumentDraftValueOrigin.AI_SUGGESTION ->
                            "Pochodzenie: propozycja AI" +
                                (field.confidence?.let { " · pewność modelu: ${(it * 100).toInt()}%" } ?: "")
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                if (field.review == DocumentDraftFieldReview.USER_CONFIRMED) {
                    Text("Pole sprawdzone", style = MaterialTheme.typography.labelMedium)
                    if (draft.status == DocumentDraftStatus.DRAFT) {
                        OutlinedButton(
                            onClick = { onDraftChanged(draft.unconfirmField(field.fieldId)) }
                        ) {
                            Text("Cofnij potwierdzenie")
                        }
                    }
                } else {
                    OutlinedButton(
                        enabled = draft.status == DocumentDraftStatus.DRAFT &&
                            (!field.required || field.value.isNotBlank()),
                        onClick = { onDraftChanged(draft.confirmField(field.fieldId)) }
                    ) {
                        Text("Potwierdź pole")
                    }
                }
            }
        }
        if (draft.status == DocumentDraftStatus.APPROVED) {
            Text("Projekt zatwierdzony. Zapis lub eksport wymaga osobnej czynności.")
        } else {
            Button(
                enabled = canApprove,
                onClick = { onApproved(draft.approve(nowEpochMillis)) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Zatwierdź sprawdzony projekt")
            }
        }
    }
}
