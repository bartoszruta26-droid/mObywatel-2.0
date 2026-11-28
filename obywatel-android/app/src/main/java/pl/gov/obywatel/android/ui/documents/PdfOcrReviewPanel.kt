// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.ui.documents

import android.content.Context
import android.net.Uri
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.gov.obywatel.android.ActivityDiagnostics
import pl.gov.obywatel.android.ActivityHistoryStore
import pl.gov.obywatel.android.documentprocessing.FallbackTextRecognizerEngine
import pl.gov.obywatel.android.documentprocessing.ImportedPdfDocumentProcessor
import pl.gov.obywatel.android.documentprocessing.MlKitTextRecognizerEngine
import pl.gov.obywatel.android.documentprocessing.PaddleOcrModelInstaller
import pl.gov.obywatel.android.documentprocessing.PaddleOcrTextRecognizerEngine
import pl.gov.obywatel.android.documentprocessing.PdfPageProcessingResult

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

    LaunchedEffect(uri) {
        enhancedModelsInstalled = withContext(Dispatchers.IO) {
            PaddleOcrModelInstaller(context).installedModels() != null
        }
    }

    OutlinedButton(
        onClick = { dialogVisible = true },
        modifier = modifier.fillMaxWidth()
    ) { Text("Rozpoznaj tekst PDF (OCR)") }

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
