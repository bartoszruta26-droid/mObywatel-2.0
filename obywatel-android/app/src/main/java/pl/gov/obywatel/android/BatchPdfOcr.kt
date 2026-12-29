// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.documentfile.provider.DocumentFile
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

internal enum class OcrFormat(val mime: String) {
    TXT("text/plain"), MD("text/markdown"), RTF("application/rtf"), DOC("application/msword")
}

internal fun ocrEncoded(text: String, format: OcrFormat): ByteArray = when (format) {
    OcrFormat.DOC -> OcrWord.encode(text)
    OcrFormat.RTF -> buildString {
        append("{\\rtf1\\ansi\\uc1\\deff0{\\fonttbl{\\f0 Arial;}}\\f0\\fs22 ")
        for (c in text) when (c) {
            '\\', '{', '}' -> append('\\').append(c)
            '\n' -> append("\\par\n")
            '\t' -> append("\\tab ")
            in ' '..'~' -> append(c)
            else -> append("\\u").append(c.code.toShort().toInt()).append('?')
        }
        append('}')
    }.toByteArray()
    OcrFormat.MD -> text.lines().joinToString("  \n").toByteArray()
    OcrFormat.TXT -> text.toByteArray()
}

private suspend fun Context.scanPdf(uri: Uri, progress: (String) -> Unit): String {
    val result = StringBuilder()
    val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        checkNotNull(contentResolver.openFileDescriptor(uri, "r")).use { descriptor ->
            PdfRenderer(descriptor).use { pdf ->
                for (i in 0 until pdf.pageCount) {
                    currentCoroutineContext().ensureActive()
                    progress("Strona " + (i + 1) + "/" + pdf.pageCount)
                    pdf.openPage(i).use { page ->
                        val scale = minOf(3.0, 2400.0 / maxOf(page.width, page.height))
                        val bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val text = withContext(NonCancellable) {
                                reader.process(InputImage.fromBitmap(bitmap, 0)).await().text
                            }
                            if (i > 0) result.append("\n\n")
                            result.append(text)
                            check(result.length < 3000000) { "Dokument przekracza limit 3 mln znaków" }
                        } finally { bitmap.recycle() }
                    }
                }
            }
        }
        check(result.isNotBlank()) { "Nie rozpoznano tekstu" }
        return result.toString()
    } finally { reader.close() }
}

@Composable
internal fun BatchPdfOcr() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var formats by remember { mutableStateOf(setOf(OcrFormat.TXT)) }
    var status by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        files = (files + it).distinct()
    }
    val destination = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null && job == null) job = scope.launch {
            errors = ""
            var saved = 0
            try {
                withContext(Dispatchers.IO) {
                    val folder = ModelCopies.folder(context, tree)
                    for ((i, uri) in files.withIndex()) {
                        ensureActive()
                        val label = "PDF " + (i + 1) + "/" + files.size
                        try {
                            val title = DocumentFile.fromSingleUri(context, uri)?.name.orEmpty()
                                .substringBeforeLast('.').replace(Regex("[^\\p{L}\\p{N} _.-]"), "_")
                                .take(70).ifBlank { "PDF-" + (i + 1) }
                            val text = context.scanPdf(uri) { status = label + " • " + it }
                            for (format in formats) {
                                ensureActive()
                                val bytes = ocrEncoded(text, format)
                                val name = title + "-OCR." + format.name.lowercase()
                                val doc = checkNotNull(folder.createFile(format.mime, name)) { "Nie można utworzyć pliku" }
                                try {
                                    checkNotNull(context.contentResolver.openOutputStream(doc.uri)).use { it.write(bytes) }
                                    saved++
                                } catch (e: Exception) { doc.delete(); throw e }
                            }
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) {
                            val cause = if (e is SecurityException) "Brak dostępu lub wymagane hasło" else e.message ?: "Nie można odczytać PDF"
                            errors += label + " • " + cause.take(120) + "\n"
                        }
                    }
                }
                status = "Zapisano plików: " + saved
            } catch (e: CancellationException) { status = "Przerwano. Zapisano: " + saved; throw e }
            catch (e: Exception) { status = e.message ?: "Nie udało się otworzyć folderu" }
            finally { job = null }
        }
    }
    Column {
        Text("OCR na urządzeniu • dokumenty, do których masz prawo dostępu. Oryginały pozostają bez zmian. Eksport obejmuje tekst bez układu strony. PDF wymagające hasła do otwarcia zostaną pominięte.")
        OutlinedButton(enabled = job == null, onClick = { choose.launch(arrayOf("application/pdf")) }) {
            Text("Dodaj PDF • wybrano " + files.size)
        }
        for (f in OcrFormat.values()) Row {
            Checkbox(checked = f in formats, enabled = job == null, onCheckedChange = {
                formats = if (it) formats + f else formats - f
            })
            Text(f.name)
        }
        if (job == null) {
            Button(enabled = files.isNotEmpty() && formats.isNotEmpty(), onClick = { destination.launch(null) }) {
                Text("Wybierz folder i rozpocznij OCR")
            }
            TextButton(onClick = { files = emptyList(); errors = ""; status = "" }) { Text("Wyczyść listę") }
        } else TextButton(onClick = { job?.cancel() }) { Text("Przerwij po stronie") }
        Text(status)
        if (errors.isNotEmpty()) Text(errors)
    }
}
