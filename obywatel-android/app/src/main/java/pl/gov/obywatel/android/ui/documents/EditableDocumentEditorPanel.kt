// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.ui.documents

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraft
import pl.gov.obywatel.android.ActivityHistoryStore
import pl.gov.obywatel.android.documentprocessing.EditableDocument
import pl.gov.obywatel.android.documentprocessing.BlockOrigin
import pl.gov.obywatel.android.documentprocessing.BlockReviewState
import pl.gov.obywatel.android.documentprocessing.EditableDocumentEditor
import pl.gov.obywatel.android.documentprocessing.DocxExportMode
import pl.gov.obywatel.android.documentprocessing.ImageDocumentBlock
import pl.gov.obywatel.android.documentprocessing.TableCell
import pl.gov.obywatel.android.documentprocessing.TableDocumentBlock
import pl.gov.obywatel.android.documentprocessing.TextDocumentBlock

/**
 * Editor for OCR/PDF-derived blocks. The host owns SAF image replacement and
 * writing exported bytes to a user-selected destination.
 */
@Composable
internal fun EditableDocumentEditorPanel(
    document: EditableDocument,
    onDocumentChanged: (EditableDocument) -> Unit,
    onExport: (EditableDocument, DocxExportMode) -> Unit,
    onReplaceImage: (blockId: String) -> Unit,
    assistantDraft: DocumentDraft? = null,
    assistantDraftNowEpochMillis: Long? = null,
    onAssistantDraftChanged: ((DocumentDraft) -> Unit)? = null,
    onAssistantDraftApproved: ((DocumentDraft) -> Unit)? = null,
    modifier: Modifier = Modifier,
    exportBusy: Boolean = false
) {
    val context = LocalContext.current
    var current by remember(document.id) { mutableStateOf(document) }
    val editedTextBlocks = remember(document.id) { mutableStateListOf<String>() }
    val editedTableBlocks = remember(document.id) { mutableStateListOf<String>() }
    LaunchedEffect(document) { current = document }

    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(current.title, style = MaterialTheme.typography.titleLarge)
        if (assistantDraft != null &&
            assistantDraftNowEpochMillis != null &&
            onAssistantDraftChanged != null &&
            onAssistantDraftApproved != null
        ) {
            AssistantDocumentDraftReviewPanel(
                draft = assistantDraft,
                nowEpochMillis = assistantDraftNowEpochMillis,
                onDraftChanged = onAssistantDraftChanged,
                onApproved = onAssistantDraftApproved,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            "Popraw tekst i komórki tabel, ustaw kolejność elementów oraz zastąp grafikę. Zmiany dotyczą kopii roboczej; oryginalny PDF pozostaje bez zmian.",
            style = MaterialTheme.typography.bodySmall
        )
        current.pages.forEach { page ->
            Text("Strona ${page.number}", style = MaterialTheme.typography.titleMedium)
            page.blocks.sortedBy { it.readingOrder }.forEachIndexed { index, block ->
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            when (block) {
                                is TextDocumentBlock -> "Tekst"
                                is TableDocumentBlock -> "Tabela"
                                is ImageDocumentBlock -> "Obraz: ${block.asset.fileName}"
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge
                        )
                        OutlinedButton(
                            enabled = index > 0,
                            onClick = { current = moveBlock(current, page.number, index, index - 1); onDocumentChanged(current); ActivityHistoryStore.record(context, "Dokumenty", "Zmieniono kolejność bloków dokumentu", "Strona: ${page.number}") }
                        ) { Text("↑") }
                        OutlinedButton(
                            enabled = index < page.blocks.size - 1,
                            onClick = { current = moveBlock(current, page.number, index, index + 1); onDocumentChanged(current); ActivityHistoryStore.record(context, "Dokumenty", "Zmieniono kolejność bloków dokumentu", "Strona: ${page.number}") }
                        ) { Text("↓") }
                    }
                    if (block.provenance.origin == BlockOrigin.OCR) {
                        val review = block.provenance.reviewState
                        val label = when (review) {
                            BlockReviewState.UNREVIEWED -> "niesprawdzony"
                            BlockReviewState.NEEDS_REVIEW -> "wymaga sprawdzenia"
                            BlockReviewState.CORRECTED -> "po korekcie"
                            BlockReviewState.APPROVED -> "sprawdzony przez użytkownika"
                        }
                        Text("OCR: $label", style = MaterialTheme.typography.bodySmall)
                        block.provenance.originalText?.let { original ->
                            Text("Przed korektą: $original", style = MaterialTheme.typography.bodySmall)
                        }
                        block.provenance.confidence?.let { confidence ->
                            Text("Pewność OCR: ${(confidence * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(enabled = review != BlockReviewState.APPROVED, onClick = {
                            current = EditableDocumentEditor.reviewOcrBlock(current, block.id, BlockReviewState.APPROVED)
                            onDocumentChanged(current)
                        }) { Text("Oznacz jako sprawdzony") }
                        OutlinedButton(enabled = review != BlockReviewState.NEEDS_REVIEW, onClick = {
                            current = EditableDocumentEditor.reviewOcrBlock(current, block.id, BlockReviewState.NEEDS_REVIEW)
                            onDocumentChanged(current)
                        }) { Text("Wymaga sprawdzenia") }
                    }
                    when (block) {
                        is TextDocumentBlock -> {
                            OutlinedTextField(
                                value = block.text,
                                onValueChange = { value ->
                                    current = EditableDocumentEditor.replaceText(current, block.id, value)
                                    onDocumentChanged(current)
                                    if (block.id !in editedTextBlocks) {
                                        editedTextBlocks.add(block.id)
                                        ActivityHistoryStore.record(context, "Dokumenty", "Edytowano tekst dokumentu", "Liczba bloków tekstowych: ${editedTextBlocks.size}")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                label = { Text("Treść") }
                            )
                        }
                        is TableDocumentBlock -> {
                            block.rows.forEachIndexed { rowIndex, row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEachIndexed { cellIndex, cell ->
                                        OutlinedTextField(
                                            value = cell.text,
                                            onValueChange = { value ->
                                                val updatedRows = block.rows.mapIndexed { r, cells ->
                                                    if (r != rowIndex) cells else cells.mapIndexed { c, old ->
                                                        if (c == cellIndex) old.copy(text = value) else old
                                                    }
                                                }
                                                current = EditableDocumentEditor.replaceTable(current, block.id, updatedRows)
                                                onDocumentChanged(current)
                                                if (block.id !in editedTableBlocks) {
                                                    editedTableBlocks.add(block.id)
                                                    ActivityHistoryStore.record(context, "Dokumenty", "Edytowano tabelę dokumentu", "Liczba tabel: ${editedTableBlocks.size}")
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            label = { Text(if (cell.isHeader) "Nagłówek" else "Komórka") },
                                            singleLine = true
                                        )
                                    }
                                }
                            }
                        }
                        is ImageDocumentBlock -> {
                            Text(
                                "${block.asset.pixelWidth} × ${block.asset.pixelHeight} px · ${block.asset.contentType}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(onClick = { onReplaceImage(block.id) }) {
                                Text("Zastąp obraz")
                            }
                        }
                    }
                }
            }
        }
        DocumentPreviewSection(current)
        Text("Eksport DOCX", style = MaterialTheme.typography.titleMedium)
        if (exportBusy) Text("Eksport DOCX jest w toku.", style = MaterialTheme.typography.bodySmall)
        Button(
            enabled = !exportBusy,
            onClick = { onExport(current, DocxExportMode.FAITHFUL_LAYOUT) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Eksportuj — wierny układ PDF") }
        OutlinedButton(
            enabled = !exportBusy,
            onClick = { onExport(current, DocxExportMode.FREE_EDITING) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Eksportuj — swobodna edycja") }
    }
}

/** Read-only preview; never changes the source or the current working copy. */
@Composable
private fun DocumentPreviewSection(document: EditableDocument) {
    var expanded by rememberSaveable(document.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = if (expanded) "Zwiń podgląd" else "Rozwiń podgląd") { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "Rozwinięta" else "Zwinięta" }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Podgląd", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(if (expanded) "−" else "+", Modifier.clearAndSetSemantics { })
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().testTag("working-copy-preview"),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Podgląd tekstowy kopii roboczej; nie odzwierciedla dokładnego układu PDF.",
                    style = MaterialTheme.typography.bodySmall)
                document.pages.forEach { page ->
                    Text("Strona ${page.number}", style = MaterialTheme.typography.titleMedium)
                    page.blocks.sortedBy { it.readingOrder }.forEach { block ->
                        when (block) {
                            is TextDocumentBlock -> Text(block.text)
                            is TableDocumentBlock -> block.rows.forEach { row -> Text(row.joinToString(" | ") { it.text }) }
                            is ImageDocumentBlock -> Text("Obraz: ${block.asset.fileName}")
                        }
                    }
                }
            }
        }
    }
}

private fun moveBlock(
    document: EditableDocument,
    pageNumber: Int,
    from: Int,
    to: Int
): EditableDocument {
    val page = document.pages.first { it.number == pageNumber }
    val ids = page.blocks.sortedBy { it.readingOrder }.map { it.id }.toMutableList()
    val moved = ids.removeAt(from)
    ids.add(to, moved)
    return EditableDocumentEditor.reorder(document, pageNumber, ids)
}
