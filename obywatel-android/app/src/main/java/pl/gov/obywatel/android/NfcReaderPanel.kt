// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Activity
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
            Button(onClick = {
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
                TextButton(enabled = selected > 0, onClick = { selected-- }) { Text("Poprzedni wpis") }
                TextButton(enabled = selected < entries.lastIndex, onClick = { selected++ }) { Text("Następny wpis") }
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
                runCatching { context.startActivity(Intent.createChooser(nfcShareIntent(item),"Udostępnij wybrany wpis NFC")) }
                    .onFailure { status = "Nie można otworzyć udostępniania." }
            }) { Text("Udostępnij wybrany wpis") }
            TextButton(onClick = { entries = emptyList() }) { Text("Wyczyść odczyt") }
        }
    }
    TextButton(onClick = close) { Text("Zamknij czytnik") }
}
