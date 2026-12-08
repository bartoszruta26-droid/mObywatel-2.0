// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalContext
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ui.documents.AssistantDocumentDraftReviewPanel

@Composable
internal fun OfficialFormPrefill(
    documentId: String,
    labels: List<String>,
    records: Map<String, Map<String, String>>,
    local: MutableMap<String, String>,
    onStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val target = remember(documentId, labels) {
        try { OfficialFormDraftAdapter.template(documentId, labels) } catch (_: IllegalArgumentException) { null }
    } ?: return
    val sources = remember(documentId, records) { officialDocTypes.filter { it.id != documentId && it.id in records } }
    if (sources.isEmpty()) return
    var choosing by remember(target) { mutableStateOf(false) }
    var draft by remember(target) { mutableStateOf<DocumentDraft?>(null) }
    val proposal = draft
    if (proposal == null) {
        Box {
            OutlinedButton(onClick = { choosing = true }) { Text("Uzupełnij dane osobowe z dokumentu") }
            DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                sources.forEach { source ->
                    DropdownMenuItem(text = { Text(OfficialDocumentContentRepository.title(context, source.id, source.title)) },
                        onClick = {
                            choosing = false
                            val sourceLabels = OfficialDocumentContentRepository.fields(context, source.id, source.fields)
                            draft = try {
                                OfficialFormDraftAdapter.proposeNames(
                                    OfficialFormDraftAdapter.template(source.id, sourceLabels),
                                    records[source.id].orEmpty(), target, local
                                )
                            } catch (_: IllegalArgumentException) { null }
                            if (draft == null) onStatus("Brak zgodnych pól imienia lub nazwiska do uzupełnienia.")
                        })
                }
            }
        }
    } else {
        AssistantDocumentDraftReviewPanel(proposal, System.currentTimeMillis(), onDraftChanged = { draft = it },
            onApproved = { approved ->
                val preview = OfficialFormDraftAdapter.preview(target, local, approved)
                if (local.any { (key, value) -> value.isNotEmpty() && preview[key] != value }) {
                    onStatus("Treść pola zmieniła się od wyboru źródła. Wybierz dokument ponownie.")
                } else {
                    local.putAll(preview)
                    onStatus("Pola wstawiono do edytora. Sprawdź formularz i wybierz zapis.")
                }
                draft = null
            })
        OutlinedButton(onClick = { draft = null }) { Text("Odrzuć propozycję") }
    }
}
