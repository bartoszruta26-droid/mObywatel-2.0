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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftTemplate
import pl.gov.obywatel.android.ui.documents.AssistantDocumentDraftReviewPanel

private data class OfficialPrefillSource(
    val id: String,
    val title: String,
    val template: DocumentDraftTemplate
)

private data class OfficialPrefillSources(
    val entries: List<OfficialPrefillSource>,
    val invalidTemplateCount: Int
)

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
    }
    if (target == null) {
        Text("Uzupełnianie danych jest niedostępne dla tego formularza.")
        return
    }
    var sourceMetadata by remember(context, documentId, records) { mutableStateOf<OfficialPrefillSources?>(null) }
    var sourceLoadFailed by remember(context, documentId, records) { mutableStateOf(false) }
    LaunchedEffect(context, documentId, records) {
        try {
            sourceMetadata = withContext(Dispatchers.IO) {
                var invalidTemplateCount = 0
                val entries = officialDocTypes.filter { it.id != documentId && it.id in records }.mapNotNull { source ->
                    ensureActive()
                    try {
                        val sourceLabels = OfficialDocumentContentRepository.fields(context, source.id, source.fields)
                        OfficialPrefillSource(
                            source.id,
                            OfficialDocumentContentRepository.title(context, source.id, source.title),
                            OfficialFormDraftAdapter.template(source.id, sourceLabels)
                        )
                    } catch (_: IllegalArgumentException) {
                        invalidTemplateCount++
                        null
                    }
                }
                OfficialPrefillSources(entries, invalidTemplateCount)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            sourceLoadFailed = true
        }
    }
    val currentValues = local.toMap()
    val eligibleSources = remember(sourceMetadata, target, records, currentValues) {
        sourceMetadata?.entries.orEmpty().filter { source ->
            OfficialFormDraftAdapter.hasNameProposal(source.template, records[source.id].orEmpty(), target, currentValues)
        }
    }
    var choosing by remember(target) { mutableStateOf(false) }
    var draft by remember(target) { mutableStateOf<DocumentDraft?>(null) }
    LaunchedEffect(eligibleSources.isEmpty()) {
        if (eligibleSources.isEmpty()) choosing = false
    }
    val proposal = draft
    if (proposal == null) {
        val metadata = sourceMetadata
        when {
            sourceLoadFailed -> Text("Nie udało się odczytać dokumentów źródłowych. Otwórz ponownie formularz, aby spróbować jeszcze raz.")
            metadata == null -> Text("Wczytywanie dokumentów źródłowych…")
            metadata.entries.isEmpty() && metadata.invalidTemplateCount > 0 ->
                Text("Nie udało się przygotować propozycji z dostępnych dokumentów źródłowych.")
            eligibleSources.isEmpty() -> Text("Brak dokumentów z pasującymi danymi do uzupełnienia pustych pól.")
            else -> Box {
                OutlinedButton(onClick = { choosing = true }) { Text("Uzupełnij dane osobowe z dokumentu") }
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    eligibleSources.forEach { source ->
                        DropdownMenuItem(text = { Text(source.title) },
                            onClick = {
                                choosing = false
                                draft = try {
                                    OfficialFormDraftAdapter.proposeNames(
                                        source.template, records[source.id].orEmpty(), target, local
                                    )
                                } catch (_: IllegalArgumentException) { null }
                                if (draft == null) onStatus("Brak zgodnych pól imienia lub nazwiska do uzupełnienia.")
                            })
                    }
                }
            }
        }
        if (metadata != null && metadata.entries.isNotEmpty() && metadata.invalidTemplateCount > 0) {
            Text("Nie udało się odczytać części dokumentów źródłowych.")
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
