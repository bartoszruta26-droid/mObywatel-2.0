// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

internal object ArchiveWrite {
    fun verified(bytes: ByteArray, open: (String) -> OutputStream?, read: () -> InputStream?) {
        require(bytes.isNotEmpty())
        val stream = try { open("wt") }
            catch (_: java.io.IOException) { null }
            catch (_: IllegalArgumentException) { null }
            catch (_: UnsupportedOperationException) { null }
        (stream ?: open("w") ?: error("No output stream")).use {
            it.write(bytes)
            it.flush()
        }
        val buffer = ByteArray(16384)
        try {
            (read() ?: error("No verification stream")).use { source ->
                var offset = 0
                while (offset < bytes.size) {
                    val count = source.read(buffer, 0, minOf(buffer.size, bytes.size - offset))
                    check(count > 0) { "Empty or truncated archive" }
                    for (i in 0 until count) check(buffer[i] == bytes[offset + i])
                    offset += count
                }
                check(source.read() == -1)
            }
        } finally {
            buffer.fill(0)
        }
    }
}

// Keep the PIN-bearing payload in memory only, never in savedInstanceState.
internal class ArchiveExportState : ViewModel() {
    val message = mutableStateOf("")
    private var status by message
    var busy by mutableStateOf(false)
    var pending by mutableStateOf<ByteArray?>(null)
        private set
    private var plain = false

    fun start(bytes: ByteArray, vcard: Boolean, launch: (String) -> Unit) {
        if (bytes.isEmpty() || pending != null || busy) {
            bytes.fill(0)
            status = "Nie można rozpocząć eksportu. Sprawdź dane i poprzedni zapis."
            return
        }
        pending = bytes
        plain = vcard
        status = "Wybierz miejsce zapisu kopii."
        try {
            launch(if (vcard) "obywatel-archiwum.vcf" else "obywatel-archiwum.owdb")
        } catch (_: Exception) {
            bytes.fill(0)
            pending = null
            status = "Nie udało się otworzyć wyboru miejsca zapisu."
        }
    }

    fun finish(context: Context, uri: Uri?) {
        val bytes = pending
        val vcard = plain
        pending = null
        if (uri == null) {
            bytes?.fill(0)
            status = "Eksport anulowany."
            return
        }
        if (bytes == null) {
            status = "Android przerwał eksport. Plik może mieć 0 B. Wykonaj kopię ponownie."
            android.widget.Toast.makeText(context, status, android.widget.Toast.LENGTH_LONG).show()
            return
        }
        busy = true
        status = "Zapisywanie i weryfikacja kopii…"
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    ArchiveWrite.verified(bytes, { resolver.openOutputStream(uri, it) },
                        { resolver.openInputStream(uri) })
                    runCatching {
                        ActivityHistoryStore.record(context, "Import i eksport",
                            if (vcard) "Zapisano jawne archiwum vCard" else "Zapisano szyfrowane archiwum",
                            details = "Rozmiar: ${bytes.size} bajtów")
                    }
                }
                status = "Zapisano i zweryfikowano kopię (${bytes.size} B)." +
                    if (vcard) " Chroń plik vCard — zawiera dane i PIN." else ""
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                status = "Nie potwierdzono poprawnej kopii. Nie używaj pliku. Ponów zapis w pamięci wewnętrznej."
            } finally {
                bytes.fill(0)
                busy = false
            }
        }
    }

    override fun onCleared() {
        pending?.fill(0)
        pending = null
    }
}

internal class ArchiveExportHost(private val activity: ComponentActivity) {
    val state = ViewModelProvider(activity)[ArchiveExportState::class.java]
    private val app = activity.applicationContext
    private fun picker(key: String, mime: String) = activity.activityResultRegistry.register(
        key, activity, ActivityResultContracts.CreateDocument(mime)
    ) { state.finish(app, it) }

    private val plain = picker("backup.vcard.v1", "text/vcard")
    private val encrypted = picker("backup.owdb.v1", "application/octet-stream")

    fun start(bytes: ByteArray, vcard: Boolean) = state.start(bytes, vcard) { name ->
        (if (vcard) plain else encrypted).launch(name)
    }
}

internal val LocalArchiveExport = compositionLocalOf<ArchiveExportHost> { error("Missing export host") }
