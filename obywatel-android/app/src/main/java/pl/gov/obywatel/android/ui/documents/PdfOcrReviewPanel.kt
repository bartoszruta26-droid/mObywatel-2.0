// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.ui.documents

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.InputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.gov.obywatel.android.ActivityDiagnostics
import pl.gov.obywatel.android.ActivityHistoryStore
import pl.gov.obywatel.android.documentprocessing.BlockOrigin
import pl.gov.obywatel.android.documentprocessing.BlockProvenance
import pl.gov.obywatel.android.documentprocessing.DocumentImageAsset
import pl.gov.obywatel.android.documentprocessing.EditableDocument
import pl.gov.obywatel.android.documentprocessing.EditableDocumentEditor
import pl.gov.obywatel.android.documentprocessing.EditableDocxExporter
import pl.gov.obywatel.android.documentprocessing.DocxExportMode
import pl.gov.obywatel.android.documentprocessing.ImageDocumentBlock
import pl.gov.obywatel.android.documentprocessing.TextDocumentBlock
import pl.gov.obywatel.android.documentprocessing.TableDocumentBlock
import pl.gov.obywatel.android.documentprocessing.OcrTableReconstructor
import pl.gov.obywatel.android.documentprocessing.FallbackTextRecognizerEngine
import pl.gov.obywatel.android.documentprocessing.ImportedPdfDocumentProcessor
import pl.gov.obywatel.android.documentprocessing.MlKitTextRecognizerEngine
import pl.gov.obywatel.android.documentprocessing.PaddleOcrModelInstaller
import pl.gov.obywatel.android.documentprocessing.PaddleOcrTextRecognizerEngine
import pl.gov.obywatel.android.documentprocessing.PdfPageProcessingResult

private data class PendingDocxExport(val sourceUri: Uri, val bytes: ByteArray)

@Composable
internal fun PdfOcrReviewPanel(
    uri: Uri,
    displayName: String,
    currentPage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestUri by rememberUpdatedState(uri)
    val results = remember(uri) { mutableStateListOf<PdfPageProcessingResult>() }
    var dialogVisible by remember(uri) { mutableStateOf(false) }
    var isProcessing by remember(uri) { mutableStateOf(false) }
    var completed by remember(uri) { mutableStateOf(0) }
    var total by remember(uri) { mutableStateOf(0) }
    var error by remember(uri) { mutableStateOf<String?>(null) }
    var processingJob by remember(uri) { mutableStateOf<Job?>(null) }
    var enhancedModelsInstalled by remember(uri) { mutableStateOf(false) }
    var installingModels by remember(uri) { mutableStateOf(false) }
    var enhancedOcrEnabled by remember(uri) { mutableStateOf(false) }
    var modelStatus by remember(uri) { mutableStateOf<String?>(null) }
    var editableDocument by remember(uri) { mutableStateOf<EditableDocument?>(null) }
    var editorLoading by remember(uri) { mutableStateOf(false) }
    var pendingImageBlockId by remember(uri) { mutableStateOf<String?>(null) }
    // Keep ownership across URI changes until the picker or writer finishes.
    var exportBusy by remember { mutableStateOf(false) }
    var pendingDocxExport by remember { mutableStateOf<PendingDocxExport?>(null) }

    val docxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    ) { destination ->
        val pending = pendingDocxExport ?: return@rememberLauncherForActivityResult
        pendingDocxExport = null
        if (destination != null && pending.sourceUri == latestUri) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(destination)?.use { it.write(pending.bytes) }
                            ?: throw IllegalStateException("Nie można zapisać pliku DOCX.")
                    }
                    ActivityHistoryStore.record(context, "Dokumenty", "Zapisano dokument DOCX", "Format: DOCX")
                    ActivityDiagnostics.record(context, "pdf.docx", "Zapisanie dokumentu DOCX", "Powodzenie")
                    if (pending.sourceUri == latestUri) modelStatus = "Zapisano dokument DOCX."
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    ActivityDiagnostics.record(context, "pdf.docx", "Zapisanie dokumentu DOCX", "Błąd", error = failure)
                    if (pending.sourceUri == latestUri) error = failure.message ?: "Nie udało się zapisać DOCX."
                } finally {
                    exportBusy = false
                }
            }
        } else {
            exportBusy = false
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { imageUri ->
        val blockId = pendingImageBlockId
        if (imageUri != null && blockId != null) {
            scope.launch {
                try {
                    val asset = withContext(Dispatchers.IO) {
                        val bytes = context.contentResolver.openInputStream(imageUri)?.use {
                            it.readBounded(MAX_REPLACEMENT_IMAGE_BYTES)
                        } ?: throw IllegalStateException("Nie można odczytać wybranego obrazu.")
                        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                        val mime = options.outMimeType
                        require(mime in setOf("image/png", "image/jpeg", "image/gif")) {
                            "Obsługiwane formaty obrazu: PNG, JPEG i GIF."
                        }
                        DocumentImageAsset(
                            id = "replaced-${System.currentTimeMillis()}",
                            fileName = imageUri.lastPathSegment ?: "obraz",
                            contentType = mime,
                            bytes = bytes,
                            pixelWidth = options.outWidth,
                            pixelHeight = options.outHeight
                        )
                    }
                    editableDocument = editableDocument?.let {
                        EditableDocumentEditor.replaceImage(it, blockId, asset)
                    }
                    ActivityHistoryStore.record(context, "Dokumenty", "Zastąpiono obraz w dokumencie", "Nowy obraz: ${asset.pixelWidth} × ${asset.pixelHeight} px")
                } catch (failure: Exception) {
                    ActivityDiagnostics.record(context, "pdf.image", "Zastąpienie obrazu w dokumencie", "Błąd", error = failure)
                    error = failure.message ?: "Nie udało się zastąpić obrazu."
                } finally {
                    pendingImageBlockId = null
                }
            }
        } else {
            pendingImageBlockId = null
        }
    }

    LaunchedEffect(uri) {
        enhancedModelsInstalled = withContext(Dispatchers.IO) {
            PaddleOcrModelInstaller(context).installedModels() != null
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { dialogVisible = true },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Rozpoznaj tekst PDF (OCR)") }
        OutlinedButton(
            enabled = editableDocument == null && !editorLoading && !isProcessing,
            onClick = prepareEditor@{
                if (editableDocument != null || editorLoading || isProcessing) return@prepareEditor
                editorLoading = true
                error = null
                scope.launch {
                    try {
                        var extracted = withContext(Dispatchers.IO) {
                            pl.gov.obywatel.android.documentprocessing.PdfNativeLayerExtractor(
                                context, context.contentResolver
                            ).extract(uri, displayName)
                        }
                        val ocrByPage = results.associateBy { it.pageNumber }
                        extracted = extracted.copy(pages = extracted.pages.map { page ->
                            val hasNativeText = page.blocks.any { it is TextDocumentBlock }
                            val ocrText = ocrByPage[page.number]?.result?.ocr?.text?.trim().orEmpty()
                            if (!hasNativeText && ocrText.isNotEmpty()) {
                                val ocrResult = ocrByPage[page.number]?.result?.ocr
                                val lines = ocrResult?.blocks.orEmpty().flatMap { it.lines }
                                val table = OcrTableReconstructor.detect(lines)
                                val remainingText = if (table == null) ocrText else {
                                    lines.filterNot { it in table.sourceLines }.joinToString("\n") { it.text }
                                        .ifBlank { "" }
                                }
                                val additions = mutableListOf<pl.gov.obywatel.android.documentprocessing.DocumentBlock>()
                                if (table != null) additions += TableDocumentBlock(
                                    id = "ocr-table-${page.number}",
                                    rows = table.rows,
                                    readingOrder = 0,
                                    provenance = BlockProvenance(BlockOrigin.OCR, provider = "geometric-table-reconstruction")
                                )
                                if (remainingText.isNotBlank()) additions += TextDocumentBlock(
                                    id = "ocr-page-${page.number}",
                                    text = remainingText,
                                    readingOrder = additions.size,
                                    provenance = BlockProvenance(BlockOrigin.OCR, provider = "PP-OCRv6/ML Kit")
                                )
                                if (additions.isEmpty()) additions += TextDocumentBlock(
                                    id = "ocr-page-${page.number}",
                                    text = ocrText,
                                    readingOrder = 0,
                                    provenance = BlockProvenance(BlockOrigin.OCR, provider = "PP-OCRv6/ML Kit")
                                )
                                page.copy(blocks = page.blocks + additions)
                            } else page
                        })
                        editableDocument = extracted
                        ActivityHistoryStore.record(context, "Import i eksport", "Zaimportowano PDF do edytora", "Liczba stron: ${extracted.pages.size}")
                        ActivityDiagnostics.record(context, "pdf.import", "Przygotowanie dokumentu PDF do edycji", "Powodzenie", extracted.pages.size.toLong())
                    } catch (failure: Exception) {
                        ActivityDiagnostics.record(context, "pdf.import", "Przygotowanie dokumentu PDF do edycji", "Błąd", error = failure)
                        error = failure.message ?: "Nie udało się przygotować dokumentu do edycji."
                    } finally {
                        editorLoading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(when {
                editableDocument != null -> "Edytor dokumentu PDF jest otwarty"
                editorLoading -> "Analizowanie warstwy PDF…"
                else -> "Otwórz edytor dokumentu PDF"
            })
        }
    }

    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    editableDocument?.let { document ->
        EditableDocumentEditorPanel(
            document = document,
            onDocumentChanged = { editableDocument = it },
            onExport = exportDocx@{ edited, mode ->
                if (exportBusy || uri != latestUri) return@exportDocx
                val sourceUri = uri
                exportBusy = true
                error = null
                scope.launch {
                    var awaitingDestination = false
                    try {
                        val bytes = withContext(Dispatchers.IO) {
                            EditableDocxExporter().exportToByteArray(edited, mode)
                        }
                        if (sourceUri != latestUri) return@launch
                        ActivityHistoryStore.record(context, "Import i eksport", "Wygenerowano dokument DOCX", "Tryb: ${if (mode == DocxExportMode.FAITHFUL_LAYOUT) "wierny układ" else "swobodna edycja"}")
                        ActivityDiagnostics.record(context, "pdf.docx", "Eksport dokumentu do DOCX", "Powodzenie")
                        val suffix = if (mode == DocxExportMode.FAITHFUL_LAYOUT) "wierny-uklad" else "edycja"
                        currentCoroutineContext().ensureActive()
                        pendingDocxExport = PendingDocxExport(sourceUri, bytes)
                        docxLauncher.launch("${displayName.substringBeforeLast('.', displayName)}-$suffix.docx")
                        awaitingDestination = true
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        if (sourceUri == latestUri) error = failure.message ?: "Nie udało się wygenerować DOCX."
                    } finally {
                        if (!awaitingDestination) {
                            pendingDocxExport = null
                            exportBusy = false
                        }
                    }
                }
            },
            onReplaceImage = { blockId ->
                pendingImageBlockId = blockId
                imageLauncher.launch("image/*")
            },
            exportBusy = exportBusy
        )
    }

    if (dialogVisible) {
        AlertDialog(
            onDismissRequest = { if (!isProcessing && !installingModels) dialogVisible = false },
            title = { Text("OCR dokumentu PDF") },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Text(
                        "Strony są renderowane i rozpoznawane kolejno. Wyniki pozostają propozycjami — aplikacja nie zapisuje ich automatycznie.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        enabled = !isProcessing && !installingModels,
                        onClick = {
                            installingModels = true
                            modelStatus = "Pobieranie wielojęzycznych modeli PP-OCRv6 (język polski)…"
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        PaddleOcrModelInstaller(context).install()
                                    }
                                    enhancedModelsInstalled = true
                                    modelStatus = "Model wielojęzyczny PP-OCRv6 (w tym język polski) zainstalowany. Możesz używać OCR rozszerzonego również bez dostępu do sieci."
                                } catch (failure: Exception) {
                                    modelStatus = failure.message ?: "Nie udało się zainstalować modelu PP-OCRv6."
                                } finally {
                                    installingModels = false
                                }
                            }
                        }
                    ) {
                        Text(
                            when {
                                installingModels -> "Pobieranie modelu PP-OCRv6 (język polski)…"
                                enhancedModelsInstalled -> "Sprawdź / uzupełnij model PP-OCRv6"
                                else -> "Pobierz model PP-OCRv6 (w tym polski; około 32 MB)"
                            }
                        )
                    }
                    if (enhancedModelsInstalled) {
                        OutlinedButton(
                            enabled = !isProcessing && !installingModels,
                            onClick = { enhancedOcrEnabled = !enhancedOcrEnabled }
                        ) {
                            Text(
                                if (enhancedOcrEnabled) "Wyłącz PP-OCRv6 — używaj ML Kit"
                                else "Włącz polski OCR PP-OCRv6 z kontrolą ML Kit"
                            )
                        }
                    }
                    modelStatus?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                    if (isProcessing) {
                        CircularProgressIndicator(Modifier.padding(top = 12.dp))
                        Text(
                            "Przetworzono $completed z $total stron",
                            modifier = Modifier.padding(top = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                        TextButton(onClick = { processingJob?.cancel() }) {
                            Text("Przerwij")
                        }
                    }
                    error?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    results.forEach { pageResult ->
                        Text(
                            "Strona ${pageResult.pageNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 14.dp)
                        )
                        if (pageResult.error != null) {
                            Text(pageResult.error, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text(
                                pageResult.result?.ocr?.text?.ifBlank { "Nie rozpoznano tekstu." }
                                    ?: "Nie rozpoznano tekstu."
                            )
                            pageResult.result?.barcodes?.forEach { barcode ->
                                Text(
                                    "Kod ${barcode.format}: ${barcode.rawValue}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Column {
                    Button(
                        enabled = !isProcessing && !installingModels,
                        onClick = {
                            results.clear()
                            error = null
                            completed = 0
                            total = 1
                            isProcessing = true
                            val diagnosticStartedAt = android.os.SystemClock.elapsedRealtime()
                            processingJob = scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        processPdfWithOcr(
                                            context, uri, displayName,
                                            currentPage..currentPage, enhancedOcrEnabled
                                        ) { done, count, result ->
                                            withContext(Dispatchers.Main.immediate) {
                                                completed = done
                                                total = count
                                                results.add(result)
                                            }
                                        }
                                    }
                                    ActivityHistoryStore.record(context, "OCR", "Rozpoznano stronę dokumentu PDF")
                                    ActivityDiagnostics.record(context, "pdf.ocr", "OCR bieżącej strony PDF", "Powodzenie",
                                        android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt)
                                } catch (cancelled: CancellationException) {
                                    ActivityHistoryStore.record(context, "OCR", "Rozpoznawanie PDF", outcome = "Anulowano")
                                    ActivityDiagnostics.record(context, "pdf.ocr", "OCR bieżącej strony PDF", "Anulowano",
                                        android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, cancelled)
                                    throw cancelled
                                } catch (failure: Exception) {
                                    ActivityHistoryStore.record(context, "OCR", "Rozpoznawanie strony PDF", outcome = "Błąd")
                                    ActivityDiagnostics.record(context, "pdf.ocr", "OCR bieżącej strony PDF", "Błąd",
                                        android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, failure)
                                    error = failure.message ?: "Nie udało się rozpoznać PDF."
                                } finally {
                                    isProcessing = false
                                    processingJob = null
                                }
                            }
                        }
                    ) { Text("Bieżąca strona (${currentPage + 1})") }
                    Button(
                        enabled = !isProcessing && !installingModels,
                        onClick = {
                            results.clear()
                            error = null
                            completed = 0
                            total = pageCount
                            isProcessing = true
                            val diagnosticStartedAt = android.os.SystemClock.elapsedRealtime()
                            processingJob = scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        processPdfWithOcr(
                                            context, uri, displayName,
                                            0 until pageCount, enhancedOcrEnabled
                                        ) { done, count, result ->
                                            withContext(Dispatchers.Main.immediate) {
                                                completed = done
                                                total = count
                                                results.add(result)
                                            }
                                        }
                                    }
                                    ActivityHistoryStore.record(context, "OCR", "Rozpoznano dokument PDF",
                                        details = "Liczba stron: $pageCount")
                                    ActivityDiagnostics.record(context, "pdf.ocr", "OCR całego dokumentu PDF", "Powodzenie",
                                        android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt)
                                } catch (cancelled: CancellationException) {
                                    ActivityHistoryStore.record(context, "OCR", "Rozpoznawanie dokumentu PDF", outcome = "Anulowano")
                                    ActivityDiagnostics.record(context, "pdf.ocr", "OCR całego dokumentu PDF", "Anulowano",
                                        android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, cancelled)
                                    throw cancelled
                                } catch (failure: Exception) {
                                    ActivityHistoryStore.record(context, "OCR", "Rozpoznawanie dokumentu PDF", outcome = "Błąd")
                                    ActivityDiagnostics.record(context, "pdf.ocr", "OCR całego dokumentu PDF", "Błąd",
                                        android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, failure)
                                    error = failure.message ?: "Nie udało się rozpoznać PDF."
                                } finally {
                                    isProcessing = false
                                    processingJob = null
                                }
                            }
                        }
                    ) { Text("Cały dokument (${pageCount} stron)") }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { dialogVisible = false },
                    enabled = !isProcessing && !installingModels
                ) { Text("Zamknij") }
            }
        )
    }
}

private suspend fun processPdfWithOcr(
    context: Context,
    uri: Uri,
    displayName: String,
    pageNumbers: IntRange,
    useEnhancedOcr: Boolean,
    onPageCompleted: suspend (completed: Int, total: Int, result: PdfPageProcessingResult) -> Unit
) {
    val enhancedEngine: PaddleOcrTextRecognizerEngine? =
        if (useEnhancedOcr) PaddleOcrModelInstaller(context).createRecognizer() else null
    try {
        val recognizer = enhancedEngine?.let {
            FallbackTextRecognizerEngine(
                primary = it,
                fallback = MlKitTextRecognizerEngine()
            )
        }
        ImportedPdfDocumentProcessor(
            contentResolver = context.contentResolver,
            textRecognizerEngine = recognizer
        ).process(uri, displayName, pageNumbers, onPageCompleted)
    } finally {
        enhancedEngine?.release()
    }
}


private const val MAX_REPLACEMENT_IMAGE_BYTES = 20 * 1024 * 1024

private fun InputStream.readBounded(maxBytes: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        total += count
        require(total <= maxBytes) { "Obraz przekracza limit 20 MB." }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}
