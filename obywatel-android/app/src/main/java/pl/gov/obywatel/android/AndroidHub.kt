// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.print.PrintManager
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.*
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.util.Locale

internal fun hubSelection(text: String, start: Int, end: Int): String =
    text.substring(minOf(start, end).coerceIn(0, text.length), maxOf(start, end).coerceIn(0, text.length))

internal fun hubChunks(text: String, limit: Int): List<String> {
    require(limit >= 2)
    val chunks = mutableListOf<String>()
    var start = 0
    while (start < text.length) {
        var end = minOf(text.length, start + limit)
        if (end < text.length && text[end - 1].isHighSurrogate()) end--
        chunks.add(text.substring(start, end))
        start = end
    }
    return chunks
}

@Composable
internal fun AndroidHub(close: () -> Unit) {
    val context = LocalContext.current
    val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
    if (activity == null) { Text("Otwórz narzędzia w aplikacji."); return }
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var field by remember { mutableStateOf(TextFieldValue()) }
    var pdf by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf("") }
    var ready by remember { mutableStateOf(false) }
    val tts = remember { TextToSpeech(context.applicationContext) { ready = it == TextToSpeech.SUCCESS } }
    DisposableEffect(tts) { onDispose { tts.stop(); tts.shutdown() } }
    val selection = hubSelection(field.text, field.selection.start, field.selection.end)
    val text = selection.ifBlank { field.text }
    fun append(value: String) {
        val next = listOf(field.text, value).filter { it.isNotBlank() }.joinToString("\n\n")
        if (next.length <= 120000) field = TextFieldValue(next)
        else status = "Przekroczono 120 000 znaków. Zapisz tekst i podziel materiał."
    }
    fun runTask(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = ""
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "Operacja nie powiodła się. Sprawdź dostęp, format pliku i wolne miejsce." }
            finally { busy = false }
        }
    }
    fun ocr(images: List<Uri>) = runTask {
        require(images.size in 1..30)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            for ((index, uri) in images.withIndex()) {
                status = "OCR • strona ${index + 1} z ${images.size}"
                val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, uri) }
                val result = recognizer.process(image).await().text
                append("— Strona ${index + 1} —\n" + result.ifBlank { "[Brak rozpoznanego tekstu]" })
                if (status.startsWith("Przekroczono")) return@runTask
            }
            status = "Zakończono OCR. Sprawdź odczyt przed użyciem."
        } finally { recognizer.close() }
    }
    fun recognizePdf(source: Uri) = runTask {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            withContext(Dispatchers.IO) {
                val fd = requireNotNull(resolver.openFileDescriptor(source, "r"))
                fd.use {
                    android.graphics.pdf.PdfRenderer(fd).use { renderer ->
                        require(renderer.pageCount in 1..100) { "Podziel dokument na części do 100 stron." }
                        for (index in 0 until renderer.pageCount) {
                            ensureActive()
                            withContext(Dispatchers.Main) { status = "OCR PDF • ${index + 1} / ${renderer.pageCount}" }
                            val bitmap = renderer.openPage(index).use { page ->
                                val scale = 2000f / maxOf(page.width, page.height)
                                android.graphics.Bitmap.createBitmap(maxOf(1, (page.width * scale).toInt()),
                                    maxOf(1, (page.height * scale).toInt()), android.graphics.Bitmap.Config.ARGB_8888).apply {
                                    eraseColor(android.graphics.Color.WHITE)
                                    page.render(this, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                }
                            }
                            val result = try {
                                recognizer.process(InputImage.fromBitmap(bitmap, 0)).await().text
                            } finally { bitmap.recycle() }
                            val full = withContext(Dispatchers.Main) {
                                append("— Strona ${index + 1} —\n" + result.ifBlank { "[Brak rozpoznanego tekstu]" })
                                status.startsWith("Przekroczono")
                            }
                            if (full) return@withContext
                        }
                    }
                }
            }
            if (!status.startsWith("Przekroczono")) status = "Zakończono OCR PDF."
        } finally { recognizer.close() }
    }
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scan = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            pdf = scan?.pdf?.uri
            ocr(scan?.pages.orEmpty().map { it.imageUri })
        }
    }
    val images = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) ocr(it)
    }
    val openPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) { pdf = it; status = "Wybrano PDF • " + it.lastPathSegment.orEmpty().substringAfterLast('/') }
    }
    fun save(uri: Uri, source: Uri?, value: String) = runTask {
        withContext(Dispatchers.IO) {
            check(source != uri)
            requireNotNull(resolver.openOutputStream(uri, "wt")).use { out ->
                if (source != null) requireNotNull(resolver.openInputStream(source)).use { check(it.copyTo(out) > 0) }
                else { require(value.isNotBlank()); out.write(value.toByteArray()) }
            }
        }
        status = "Zapisano plik."
    }
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { target ->
        if (target != null) pdf?.let { save(target, it, "") }
    }
    val saveText = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) {
        if (it != null) save(it, null, field.text)
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { words -> append(words) }
    }
    fun addFiles(files: List<Uri>) = runTask {
        require(files.size <= 40)
        for (uri in files) {
            val item = withContext(Dispatchers.IO) {
                val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                } ?: "Dokument"
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                val bytes = requireNotNull(resolver.openInputStream(uri)).use {
                    PortableArchiveIO.readBounded(it, SessionDrive.LIMIT - SessionDrive.entries.sumOf { entry -> entry.size })
                }
                Triple(name, mime, bytes)
            }
            SessionDrive.add(context, item.first, item.second, item.third)
        }
        status = "Pliki dostępne w systemowym wyborze dokumentów."
    }
    val drive = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) addFiles(it)
    }
    fun printDocument(source: Uri?) {
        runCatching { requireNotNull(activity.getSystemService(PrintManager::class.java))
            .print("Dokument", HubPrint(activity, source, text), null) }
            .onFailure { status = "Usługa drukowania jest niedostępna." }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = close) { Text("‹ Wróć") }
        Text("Centrum integracji Android", style = MaterialTheme.typography.titleLarge)
        Text("Skaner • do 30 stron, kadrowanie, filtry i OCR. Zapisz wynik przed zamknięciem.")
        Button(enabled = !busy, onClick = {
            runTask {
                val options = GmsDocumentScannerOptions.Builder().setGalleryImportAllowed(true)
                    .setPageLimit(30).setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                    .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG, GmsDocumentScannerOptions.RESULT_FORMAT_PDF).build()
                val sender = GmsDocumentScanning.getClient(options).getStartScanIntent(activity).await()
                scanner.launch(IntentSenderRequest.Builder(sender).build())
            }
        }) { Text("Skanuj dokument do PDF i tekstu") }
        OutlinedButton(enabled = !busy, onClick = { images.launch(arrayOf("image/*")) }) { Text("OCR zdjęć z plików") }
        OutlinedButton(enabled = !busy, onClick = { openPdf.launch(arrayOf("application/pdf")) }) { Text("Wybierz PDF do OCR lub wydruku") }
        pdf?.let { source ->
            OutlinedButton(enabled = !busy, onClick = { recognizePdf(source) }) { Text("OCR z PDF • do 100 stron") }
            Button(enabled = !busy, onClick = { printDocument(source) }) { Text("Drukuj PDF") }
            OutlinedButton(enabled = !busy, onClick = { savePdf.launch("Dokument.pdf") }) { Text("Zapisz kopię PDF") }
        }
        if (busy) LinearProgressIndicator()
        Text(status)
        Text("Głos i tekst • zaznacz fragment do odczytu, wydruku lub przekazania. Bez zaznaczenia używany jest cały tekst.")
        OutlinedTextField(field, { if (it.text.length <= 120000) field = it }, enabled = !busy,
            modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 10, label = { Text("Tekst roboczy") })
        Text("Dyktowanie i lektor korzystają z usług głosowych Androida. Mogą wymagać internetu.")
        OutlinedButton(enabled = !busy, onClick = {
            runCatching { speech.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pl-PL")
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)) }
                .onFailure { status = "Brak aplikacji rozpoznającej mowę." }
        }) { Text("Dyktuj po polsku") }
        Row {
            TextButton(enabled = ready && text.isNotBlank(), onClick = {
                if (tts.setLanguage(Locale.forLanguageTag("pl-PL")) < 0) status = "Zainstaluj polski głos."
                else {
                    tts.stop()
                    hubChunks(text, TextToSpeech.getMaxSpeechInputLength() - 1).forEachIndexed { index, chunk ->
                        tts.speak(chunk, TextToSpeech.QUEUE_ADD, null, "hub-$index")
                    }
                }
            }) { Text("Czytaj") }
            TextButton(onClick = { tts.stop() }) { Text("Stop") }
            TextButton(enabled = !busy, onClick = { field = TextFieldValue(); tts.stop() }) { Text("Wyczyść") }
        }
        if (text.isNotBlank()) {
            OutlinedButton(onClick = { printDocument(null) }) { Text("Drukuj tekst") }
            OutlinedButton(enabled = !busy, onClick = { saveText.launch("Odczyt.txt") }) { Text("Zapisz cały tekst TXT") }
            Button(enabled = text.length <= 16000, onClick = { command = "@Autopilot " + text }) { Text("Przygotuj polecenie dla ChatGPT") }
        }
        if (command.isNotBlank()) {
            Text("Przejrzyj treść przed przekazaniem do ChatGPT. W rozmowie wybierz Autopilot i zatwierdź wysłanie.")
            OutlinedTextField(command, { if (it.length <= 16100) command = it }, maxLines = 6)
            Button(onClick = {
                runCatching { activity.startActivity(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .setPackage("com.openai.chatgpt").putExtra(Intent.EXTRA_TEXT, command)) }
                    .onSuccess { command = "" }
                    .onFailure { status = "ChatGPT nie przyjął tekstu. Zaznacz i skopiuj go ręcznie." }
            }) { Text("Przekaż do aplikacji ChatGPT") }
            TextButton(onClick = { command = "" }) { Text("Anuluj przekazanie") }
        }
        Text("NFC • zaznacz tekst do 4096 bajtów", style = MaterialTheme.typography.titleMedium)
        HubNfc(activity, selection, ::append)
        Text("Dysk dokumentów", style = MaterialTheme.typography.titleMedium)
        Text("Wybrane pliki są widoczne w systemowym wyborze plików przez 15 minut lub do zakończenia procesu. Tylko odczyt, razem 32 MiB. Cofnięcie nie usuwa pobranych kopii.")
        OutlinedButton(enabled = !busy, onClick = { drive.launch(arrayOf("*/*")) }) { Text("Dodaj pliki na dysk") }
        pdf?.let { source ->
            TextButton(enabled = !busy, onClick = { addFiles(listOf(source)) }) { Text("Dodaj PDF na dysk") }
        }
        if (text.isNotBlank()) TextButton(enabled = !busy, onClick = {
            runTask { SessionDrive.add(context, "Tekst.txt", "text/plain", text.toByteArray()) }
        }) { Text("Dodaj tekst na dysk") }
        SessionDrive.entries.toList().forEach { item ->
            TextButton(onClick = { SessionDrive.remove(context, item.id) }) { Text("Cofnij dostęp • " + item.name) }
        }
        if (status.isNotBlank()) Text(status)
    }
}
