// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Activity
import android.nfc.*
import android.nfc.tech.Ndef
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean

internal fun ndefText(bytes: ByteArray): String {
    require(bytes.isNotEmpty())
    val status = bytes.first().toInt()
    val start = 1 + (status and 63)
    require(start <= bytes.size)
    return String(bytes, start, bytes.size - start, if (status and 128 == 0) Charsets.UTF_8 else Charsets.UTF_16)
}

@Composable
internal fun HubNfc(activity: Activity, selection: String, insert: (String) -> Unit) {
    val adapter = remember(activity) { NfcAdapter.getDefaultAdapter(activity) }
    if (adapter == null) { Text("To urządzenie nie obsługuje NFC."); return }
    var mode by remember { mutableStateOf("") }
    var payload by remember { mutableStateOf("") }
    var received by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    if (mode.isEmpty()) {
        OutlinedButton(onClick = { mode = "read"; received = "" }) { Text("Odczytaj tag NFC") }
        OutlinedButton(enabled = selection.isNotBlank() && selection.toByteArray().size <= 4096,
            onClick = { payload = selection; mode = "confirm" }) { Text("Zapisz zaznaczenie na tagu NFC") }
        if (received.isNotBlank()) {
            Text(received)
            TextButton(onClick = { insert(received); received = "" }) { Text("Dodaj odczytany tekst") }
        }
        Text(info)
    } else {
        TextButton(onClick = { mode = ""; payload = "" }) { Text("Anuluj NFC") }
        if (mode == "confirm") {
            Text("Tag będzie czytelny dla innych osób. Zastąpisz całą jego zawartość tekstem poniżej.")
            Text(payload)
            Button(onClick = { mode = "write" }) { Text("Potwierdzam zastąpienie zawartości tagu") }
        } else {
            Text("Zbliż tag NDEF w ciągu 45 sekund.")
            val write = mode == "write"
            LaunchedEffect(mode) { delay(45000); mode = ""; payload = ""; info = "Upłynął czas NFC." }
            DisposableEffect(mode, activity) {
                val active = AtomicBoolean(true)
                val claimed = AtomicBoolean(false)
                val data = payload
                val callback = NfcAdapter.ReaderCallback { tag ->
                    if (active.get() && claimed.compareAndSet(false, true)) {
                        val result = runCatching {
                            requireNotNull(Ndef.get(tag)).use { ndef ->
                                ndef.connect()
                                if (write) {
                                    val msg = NdefMessage(arrayOf(NdefRecord.createTextRecord("pl", data)))
                                    check(ndef.isWritable && msg.toByteArray().size <= ndef.maxSize && active.get())
                                    ndef.writeNdefMessage(msg)
                                    check(ndef.ndefMessage?.toByteArray()?.contentEquals(msg.toByteArray()) == true)
                                    ""
                                } else {
                                    requireNotNull(ndef.ndefMessage).records.mapNotNull { record ->
                                        if (record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT))
                                            ndefText(record.payload) else record.toUri()?.toString()
                                    }.joinToString("\n").also { require(it.isNotBlank() && it.length <= 16000) }
                                }
                            }
                        }
                        scope.launch {
                            if (active.get()) {
                                received = result.getOrDefault("")
                                info = if (result.isFailure) "Nie potwierdzono operacji. Sprawdź tag NDEF i jego pojemność."
                                    else if (write) "Zapis sprawdzony." else "Odczytano tag."
                                payload = ""
                                mode = ""
                            }
                        }
                    }
                }
                runCatching {
                    check(adapter.isEnabled)
                    adapter.enableReaderMode(activity, callback, NfcAdapter.FLAG_READER_NFC_A or
                        NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V, null)
                }.onFailure { info = "Włącz NFC i spróbuj ponownie."; mode = "" }
                onDispose { active.set(false); runCatching { adapter.disableReaderMode(activity) } }
            }
        }
    }
}
