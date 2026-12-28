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
    // Roll back only entries created by this export, never a user-selected URI.
    fun <T> publishVerified(create: () -> T, write: (T) -> Unit, publish: (T) -> Unit, discard: (T) -> Unit) {
        val target = create()
        var published = false
        try {
            write(target)
            publish(target)
            published = true
        } finally {
            if (!published) runCatching { discard(target) }
        }
    }

    @androidx.annotation.RequiresApi(29)
    fun downloads(context: Context, bytes: ByteArray, plain: Boolean): String {
        require(bytes.isNotEmpty())
        val resolver = context.contentResolver
        val name = "obywatel-archiwum-${System.currentTimeMillis()}." + if (plain) "vcf" else "owdb"
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, if (plain) "text/vcard" else "application/octet-stream")
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/")
            put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
        }
        publishVerified(
            create = { checkNotNull(resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)) },
            write = { target ->
                verified(bytes, { resolver.openOutputStream(target, it) }, { resolver.openInputStream(target) })
            },
            publish = { target ->
                val ready = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                }
                check(resolver.update(target, ready, null, null) == 1)
            },
            discard = { resolver.delete(it, null, null) }
        )
        return name
    }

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

    fun direct(context: Context, bytes: ByteArray, vcard: Boolean) {
        if (busy || pending != null || bytes.isEmpty()) {
            bytes.fill(0)
            status = "Nie można rozpocząć eksportu."
            return
        }
        write(context, bytes, vcard, null)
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
        write(context, bytes, vcard, uri)
    }

    private fun write(context: Context, bytes: ByteArray, vcard: Boolean, uri: Uri?) {
        busy = true
        status = "Zapisywanie i weryfikacja kopii…"
        viewModelScope.launch {
            try {
                val location = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val destination = if (uri == null) {
                        check(android.os.Build.VERSION.SDK_INT >= 29)
                        "Pobrane/" + ArchiveWrite.downloads(context, bytes, vcard)
                    } else {
                        ArchiveWrite.verified(bytes, { resolver.openOutputStream(uri, it) },
                            { resolver.openInputStream(uri) })
                        "Wybrany folder"
                    }
                    runCatching {
                        ActivityHistoryStore.record(context, "Import i eksport",
                            if (vcard) "Zapisano jawne archiwum vCard" else "Zapisano szyfrowane archiwum",
                            details = "Rozmiar: ${bytes.size} bajtów")
                    }
                    destination
                }
                status = "$location • Zapisano i zweryfikowano kopię (${bytes.size} B)." +
                    if (vcard) " Chroń plik vCard — zawiera dane i PIN." else ""
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                status = if (uri == null) "Nie zapisano kopii w Pobranych. Sprawdź wolne miejsce lub wybierz folder ręcznie."
                    else "Nie potwierdzono poprawnej kopii. Nie używaj pliku. Ponów zapis w pamięci wewnętrznej."
            } finally {
                bytes.fill(0)
                busy = false
                android.widget.Toast.makeText(context, status, android.widget.Toast.LENGTH_LONG).show()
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

    fun start(bytes: ByteArray, vcard: Boolean, downloads: Boolean = false) {
        if (downloads && android.os.Build.VERSION.SDK_INT >= 29) state.direct(app, bytes, vcard)
        else state.start(bytes, vcard) { name -> (if (vcard) plain else encrypted).launch(name) }
    }
}

internal val LocalArchiveExport = compositionLocalOf<ArchiveExportHost> { error("Missing export host") }
