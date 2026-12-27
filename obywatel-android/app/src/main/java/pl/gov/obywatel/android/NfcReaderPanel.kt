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
    var preview by remember { mutableStateOf<TagPreview?>(null) }
    var status by remember { mutableStateOf("") }
    if (adapter == null || activity == null) {
        Text("Czytnik NFC jest niedostępny na tym urządzeniu.")
    } else {
        Text("Odczyt pierwszego obsługiwanego wpisu NDEF. Aplikacja nie zapisuje danych na znaczniku.")
        if (scanning) {
            LifecycleResumeEffect(adapter,activity) {
                val waiting = AtomicBoolean(true)
                val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V
                runCatching {
                    adapter.enableReaderMode(activity,{ tag ->
                        val result = runCatching {
                            Ndef.get(tag)?.cachedNdefMessage?.records?.firstNotNullOfOrNull(::previewRecord)
                        }.getOrNull()
                        activity.runOnUiThread {
                            if (waiting.compareAndSet(true,false) && scanning) {
                                preview = result
                                scanning = false
                                status = if (result == null) "Brak tekstu lub obsługiwanego adresu HTTPS." else ""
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
                preview = null
                status = ""
                if (runCatching { adapter.isEnabled }.getOrDefault(false)) scanning = true
                else {
                    status = "Włącz NFC i ponów odczyt."
                    runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_NFC_SETTINGS)) }
                }
            }) { Text("Skanuj NFC") }
        }
        if (status.isNotEmpty()) Text(status)
        preview?.let { item ->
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
            TextButton(onClick = { preview = null }) { Text("Wyczyść odczyt") }
        }
    }
    TextButton(onClick = close) { Text("Zamknij czytnik") }
}
