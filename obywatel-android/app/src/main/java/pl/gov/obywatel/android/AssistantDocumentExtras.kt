// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import java.io.File

private val supplements by lazy { EncryptedFieldMapStore("assistant.supplements.v1", "assistant-supplements.enc") }

internal fun validExtraName(name: String, used: Collection<String>) =
    name.isNotBlank() && name.length <= 80 && name.toIntOrNull() == null &&
        name.none { it == ':' || it.isISOControl() } && used.none { it.equals(name,true) }

internal fun attachmentLines(text: String): String {
    require(text.length <= 32000 && text.isNotBlank())
    return text.removePrefix("\uFEFF").lineSequence().map { it.trim() }
        .filter { it.isNotBlank() }.joinToString("\n")
}

internal fun forgetSupplements(context: Context, id: String) {
    synchronized(supplements) {
        val all = supplements.loadStrict(context)
        if (id in all) supplements.save(context, all - id)
    }
}

@Composable
internal fun ExtraDocumentFields(id: String) {
    val context = LocalContext.current
    val bridge = LocalFormBridge.current ?: return
    var saved by remember(id) { mutableStateOf<Map<String,String>?>(null) }
    var values by remember(id) { mutableStateOf<Map<String,String>>(emptyMap()) }
    var label by remember(id) { mutableStateOf("") }
    var status by remember(id) { mutableStateOf("") }
    var expanded by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        try {
            val data = withContext(Dispatchers.IO) { supplements.loadStrict(context)[id].orEmpty() }
            saved = data
            values = data
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { status = "Nie można odczytać pól dodatkowych." }
    }
    TextButton(onClick = { expanded = !expanded }) { Text("Własne pola dokumentu (" + values.size + ")") }
    for ((name,value) in values) key(id,name) {
        RegisterFormField("extra:$id:$name",name,value, { values = values + (name to it) })
        if (expanded) {
            OutlinedTextField(value, { if (it.length <= 32000) values = values + (name to it) }, label = { Text(name) })
            TextButton(onClick = { values = values - name }) { Text("Usuń pole") }
        }
    }
    if (expanded && saved != null) {
        OutlinedTextField(label, { label = it }, singleLine = true, label = { Text("Nazwa nowego pola") })
        TextButton(enabled = values.size < 64 && validExtraName(label.trim(),bridge.slots.map { it.label }),
            onClick = { values = values + (label.trim() to ""); label = "" }) { Text("Dodaj pole") }
    }
    if (saved != null && saved != values) {
        Text("Zapisz własne pola oddzielnie przed zamknięciem formularza.")
        Button(onClick = {
            try {
                synchronized(supplements) {
                    val all = supplements.loadStrict(context)
                    check(all[id].orEmpty() == saved)
                    supplements.save(context, if (values.isEmpty()) all - id else all + (id to values))
                }
                saved = values
                status = "Zapisano własne pola."
            } catch (_: Exception) { status = "Nie zapisano pól. Sprawdź bieżący dokument." }
        }) { Text("Zapisz własne pola") }
        TextButton(onClick = { values = saved.orEmpty(); status = "" }) { Text("Cofnij zmiany pól") }
    } else if (status.isNotEmpty()) Text(status)
    if (status.isNotEmpty() && saved != null && saved != values) Text(status)
}

private fun scanPage(bitmap: Bitmap): String {
    val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    return try { Tasks.await(client.process(InputImage.fromBitmap(bitmap,0))).text }
    finally { client.close(); bitmap.recycle() }
}

private fun readSource(context: Context, doc: String, item: OriginalAttachment, page: Int): Pair<String,Int> {
    val bytes = OriginalAttachmentStore.readForForm(context,doc,item)
    try {
        if (item.mime == "application/pdf") {
            val temp = File.createTempFile("form-", ".pdf", context.cacheDir)
            try {
                ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_WRITE).use { fd ->
                    check(temp.delete())
                    ParcelFileDescriptor.AutoCloseOutputStream(ParcelFileDescriptor.dup(fd.fileDescriptor)).use { it.write(bytes) }
                    PdfRenderer(fd).use { pdf ->
                        require(page in 0 until pdf.pageCount)
                        pdf.openPage(page).use { p ->
                            val scale = 2000f / maxOf(p.width,p.height)
                            val image = Bitmap.createBitmap((p.width*scale).toInt().coerceAtLeast(1),
                                (p.height*scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                            image.eraseColor(android.graphics.Color.WHITE)
                            p.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            return scanPage(image).trim().take(32000) to pdf.pageCount
                        }
                    }
                }
            } finally { temp.delete() }
        }
        if (item.mime.startsWith("image/")) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
            options.inJustDecodeBounds = false
            options.inSampleSize = 1
            while (maxOf(options.outWidth,options.outHeight)/options.inSampleSize > 3000) options.inSampleSize *= 2
            return attachmentLines(scanPage(requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)))) to 1
        }
        require(bytes.size <= 128000)
        return attachmentLines(bytes.decodeToString(throwOnInvalidSequence = true)) to 1
    } finally { bytes.fill(0) }
}

@Composable
internal fun AttachmentToForm(doc: String, item: OriginalAttachment) {
    val bridge = LocalFormBridge.current ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(0) }
    var pages by remember { mutableStateOf(1) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    if (pages > 1) {
        Text("Strona ${page+1} z $pages")
        TextButton(enabled = !busy && page > 0,onClick = { page-- }) { Text("Poprzednia") }
        TextButton(enabled = !busy && page+1 < pages,onClick = { page++ }) { Text("Następna") }
    }
    TextButton(enabled = !busy && bridge.slots.isNotEmpty(), onClick = {
        val fields = bridge.slots.toList()
        busy = true
        status = ""
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { readSource(context,doc,item,page) }
                pages = result.second
                require(result.first.isNotBlank())
                check(fields == bridge.slots.toList())
                bridge.source = fields to result.first
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "Nie odczytano tekstu. Sprawdź plik, stronę i limit 32 000 znaków." }
            finally { busy = false }
        }
    }) { Text(if (busy) "Odczytywanie…" else "Odczytaj do formularza") }
    if (status.isNotBlank()) Text(status)
}
