// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.nfc.*
import android.nfc.tech.Ndef
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean

internal fun nfcText(payload: ByteArray): String? {
    if (payload.size !in 2..8192) return null
    val status = payload[0].toInt() and 255
    val start = 1 + (status and 63)
    if (start >= payload.size || status and 64 != 0) return null
    val encoding = if (status and 128 == 0) Charsets.UTF_8 else Charsets.UTF_16
    return runCatching {
        encoding.newDecoder().decode(java.nio.ByteBuffer.wrap(payload,start,payload.size-start)).toString()
    }.getOrNull()?.takeIf { it.isNotBlank() }
}

internal fun nfcWeb(value: String): String? = runCatching {
    val uri = URI(value)
    require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.rawUserInfo == null)
    uri.toASCIIString()
}.getOrNull()

internal data class TagPreview(val text: String, val url: Boolean)

internal fun previewRecord(record: NdefRecord): TagPreview? {
    if (record.tnf != NdefRecord.TNF_WELL_KNOWN || record.payload.size > 8192) return null
    return when {
        record.type.contentEquals(NdefRecord.RTD_TEXT) -> nfcText(record.payload)?.let { TagPreview(it,false) }
        record.type.contentEquals(NdefRecord.RTD_URI) -> record.toUri()?.let { nfcWeb(it.toString()) }?.let { TagPreview(it,true) }
        else -> null
    }
}

internal fun writeNfcEntry(item: TagPreview, output: java.io.OutputStream?) {
    checkNotNull(output).use { it.write(item.text.toByteArray(Charsets.UTF_8)) }
}

internal fun nfcClipboardEntry(item: TagPreview): ClipData =
    ClipData.newPlainText("Wpis NFC", item.text).apply {
        description.extras = android.os.PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
    }

internal fun nfcShareIntent(item: TagPreview) = Intent(Intent.ACTION_SEND)
    .setType("text/plain").putExtra(Intent.EXTRA_TEXT, item.text)

internal fun tagEntries(message: NdefMessage?): List<TagPreview> =
    message?.records?.asSequence()?.mapNotNull(::previewRecord)?.distinct()?.take(10)?.toList().orEmpty()

private tailrec fun Context.readerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.readerActivity()
    else -> null
}

@Composable
internal fun NfcReaderPanel(close: () -> Unit) {
    val context = LocalContext.current
    val activity = context.readerActivity()
    val adapter = remember(context) { runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull() }
    var scanning by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf(emptyList<TagPreview>()) }
    var selected by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<TagPreview?>(null) }
    val saveEntry = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val snapshot = pending
        if (uri == null || snapshot == null) {
            pending = null
            status = if (uri == null) "Anulowano zapis." else "Utracono odczyt. Zeskanuj znacznik ponownie."
        } else {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        writeNfcEntry(snapshot, context.contentResolver.openOutputStream(uri, "wt"))
                    }
                    status = "Zapisano wpis NFC w pliku TXT."
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    status = "Nie udało się zapisać wpisu NFC. Wybierz inne miejsce."
                } finally {
                    pending = null
                }
            }
        }
    }
    if (adapter == null || activity == null) {
        Text("Czytnik NFC jest niedostępny na tym urządzeniu.")
    } else {
        Text("Odczyt do 10 różnych wpisów NDEF. Aplikacja nie zapisuje danych na znaczniku.")
        if (scanning) {
            LifecycleResumeEffect(adapter,activity) {
                val waiting = AtomicBoolean(true)
                val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V
                runCatching {
                    adapter.enableReaderMode(activity,{ tag ->
                        val result = runCatching {
                            tagEntries(Ndef.get(tag)?.cachedNdefMessage)
                        }.getOrNull()
                        activity.runOnUiThread {
                            if (waiting.compareAndSet(true,false) && scanning) {
                                entries = result.orEmpty()
                                selected = 0
                                scanning = false
                                status = if (entries.isEmpty()) "Brak tekstu lub obsługiwanego adresu HTTPS." else ""
                            }
                        }
                    },flags,null)
                }.onFailure { scanning = false; status = "Nie można uruchomić NFC." }
                onPauseOrDispose {
                    waiting.set(false)
                    runCatching { adapter.disableReaderMode(activity) }
                    scanning = false
                }
            }
            Text("Zbliż znacznik do czytnika NFC.")
            TextButton(onClick = { scanning = false }) { Text("Zatrzymaj skanowanie") }
        } else {
            Button(enabled = pending == null, onClick = {
                entries = emptyList()
                status = ""
                if (runCatching { adapter.isEnabled }.getOrDefault(false)) scanning = true
                else {
                    status = "Włącz NFC i ponów odczyt."
                    runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_NFC_SETTINGS)) }
                }
            }) { Text("Skanuj NFC") }
        }
        if (status.isNotEmpty()) Text(status)
        entries.getOrNull(selected)?.let { item ->
            if (entries.size > 1) {
                Text("Wpis ${selected + 1} z ${entries.size}")
                TextButton(enabled = pending == null && selected > 0, onClick = { selected--; status = "" }) { Text("Poprzedni wpis") }
                TextButton(enabled = pending == null && selected < entries.lastIndex, onClick = { selected++; status = "" }) { Text("Następny wpis") }
            }
            androidx.compose.foundation.text.selection.SelectionContainer { Text(item.text) }
            if (item.url) {
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(item.text))
                        .addCategory(Intent.CATEGORY_BROWSABLE)) }.onFailure { status = "Nie można otworzyć adresu." }
                }) { Text("Otwórz adres HTTPS") }
            } else {
                TextButton(onClick = {
                    context.startActivity(Intent(context,MainActivity::class.java).setAction(OPEN_READER)
                        .putExtra(Intent.EXTRA_TEXT,item.text))
                }) { Text("Przekaż do lektora") }
            }
            TextButton(onClick = {
                status = runCatching {
                    val clipboard = checkNotNull(context.getSystemService(ClipboardManager::class.java))
                    clipboard.setPrimaryClip(nfcClipboardEntry(item))
                    if (android.os.Build.VERSION.SDK_INT < 33) "Skopiowano wpis NFC." else ""
                }.getOrElse { "Nie udało się skopiować wpisu NFC." }
            }) { Text("Kopiuj wybrany wpis") }
            TextButton(onClick = {
                runCatching { context.startActivity(Intent.createChooser(nfcShareIntent(item),"Udostępnij wybrany wpis NFC")) }
                    .onFailure { status = "Nie można otworzyć udostępniania." }
            }) { Text("Udostępnij wybrany wpis") }
            TextButton(enabled = pending == null, onClick = {
                pending = item
                status = "Zapisywanie wpisu…"
                runCatching { saveEntry.launch("NFC-${selected + 1}.txt") }.onFailure {
                    pending = null
                    status = "Nie można otworzyć okna zapisu."
                }
            }) { Text("Zapisz wybrany wpis jako TXT") }
            TextButton(enabled = pending == null, onClick = { entries = emptyList(); status = "" }) { Text("Wyczyść odczyt") }
        }
    }
    TextButton(onClick = close) { Text("Zamknij czytnik") }
}
