// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.ClipData
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

class NextcloudFileProvider : FileProvider()

@Composable
internal fun NextcloudFilesPanel(account: NextcloudAccount) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val browser = remember(account) { CloudBrowser(account) }
    val session = backgroundTasks().cloudSession(account)
    val scope = session.scope
    val screen = rememberCoroutineScope()
    var path by session.path
    var entries by session.entries
    var selected by remember { mutableStateOf<CloudEntry?>(null) }
    var pending by remember { mutableStateOf<List<String>?>(null) }
    var busy by session.fileBusy
    var status by session.fileStatus
    var limit by remember { mutableIntStateOf(30) }
    var password by remember { mutableStateOf("") }
    var days by remember { mutableIntStateOf(1) }
    var link by session.link
    var showLink by remember { mutableStateOf(false) }
    var linkName by session.linkName

    fun perform(failure: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = ""
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: java.nio.file.FileAlreadyExistsException) { status = "Plik już istnieje. Zmień nazwę przed wysłaniem." }
            catch (e: GuestShareError) { status = e.hint }
            catch (_: Exception) { status = failure }
            finally { busy = false }
        }
    }

    suspend fun refresh(next: List<String>) {
        entries = withContext(Dispatchers.IO) { browser.list(next) }
        session.loaded = true
        path = next
        selected = null
        password = ""
        limit = 30
    }
    fun navigate(next: List<String>) = perform("Nie udało się odczytać folderu.") { refresh(next) }
    LaunchedEffect(browser) { if (!session.loaded && !busy) navigate(emptyList()) }

    val upload = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val destination = pending
        pending = null
        if (uri != null && destination != null) perform("Nie udało się wysłać pliku. Sprawdź dostęp i wolne miejsce.") {
            withContext(Dispatchers.IO) { browser.upload(destination, resolver, uri) }
            status = "Plik wysłany."
            try { refresh(destination) } catch (_: Exception) { status = "Plik wysłany. Odśwież folder." }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val source = pending
        pending = null
        if (uri != null && source != null) perform("Pobieranie nie powiodło się. Kopia może być niepełna.") {
            withContext(Dispatchers.IO) { browser.download(source) { requireNotNull(resolver.openOutputStream(uri, "wt")) } }
            status = "Zapisano plik."
        }
    }

    fun open(name: String, send: Boolean) = perform("Sprawdź połączenie, miejsce i aplikację do otwarcia pliku.") {
        val file = withContext(Dispatchers.IO) {
            val root = File(context.cacheDir, "nextcloud-open")
            root.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 86400000L }
                ?.forEach { it.deleteRecursively() }
            val dir = File(root, UUID.randomUUID().toString())
            check(dir.mkdirs())
            val copy = File(dir, cloudName(name))
            try { browser.download(path + name) { copy.outputStream() } }
            catch (e: Exception) { dir.deleteRecursively(); throw e }
            copy
        }
        if (!screen.isActive) return@perform
        val uri = FileProvider.getUriForFile(context, context.packageName + ".nextcloudfiles", file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        val intent = if (send) Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            else Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
        intent.clipData = ClipData.newRawUri(name, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, name))
    }

    fun copyUrl(url: String) {
        status = try {
            val clip = ClipData.newPlainText("Nextcloud", url)
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                clip.description.extras = android.os.PersistableBundle().apply {
                    putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
            requireNotNull(context.getSystemService(android.content.ClipboardManager::class.java))
                .setPrimaryClip(clip)
            "Skopiowano link do schowka."
        } catch (_: Exception) { "Nie udało się skopiować. Zaznacz adres ręcznie." }
        android.widget.Toast.makeText(context, status, android.widget.Toast.LENGTH_SHORT).show()
    }

    @Composable
    fun address(url: String, label: String) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SelectionContainer(Modifier.weight(1f)) { Text(url) }
            IconButton(onClick = { copyUrl(url) }) { Icon(Icons.Filled.ContentCopy, label) }
        }
    }

    fun sendUrl(url: String) = perform("Brak aplikacji do udostępniania.") {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, url), "Wyślij link"))
    }

    Column {
        Text("Folder /" + path.joinToString("/"))
        if (busy) { LinearProgressIndicator(); Text("Praca w tle • możesz opuścić ekran") }
        if (status.isNotEmpty()) Text(status)
        if (path.isNotEmpty()) OutlinedButton(enabled = !busy, onClick = { navigate(path.dropLast(1)) }) { Text("Folder wyżej") }
        OutlinedButton(enabled = !busy, onClick = { navigate(path) }) { Text("Odśwież") }
        Button(enabled = !busy, onClick = { pending = path; upload.launch(arrayOf("*/*")) }) { Text("Wyślij plik do tego folderu") }

        link?.let { guest ->
            Text("Link do „$linkName” ważny do " + guest.expires + " (czas Nextcloud)")
            address(guest.url.toString(), "Kopiuj link publiczny")
            if (showLink) AlertDialog(
                onDismissRequest = { showLink = false },
                title = { Text("Link do „$linkName”") },
                text = {
                    Column {
                        Text("Wygasa: ${guest.expires} (Nextcloud)")
                        address(guest.url.toString(), "Kopiuj adres linku")
                        if (guest.direct) {
                            Text("Bezpośrednie pobieranie")
                            address(guest.url.newBuilder().addPathSegment("download").build().toString(), "Kopiuj URL pobrania")
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { sendUrl(guest.url.toString()) }) { Text("Wyślij link") } },
                dismissButton = { TextButton(onClick = { showLink = false }) { Text("Zamknij") } }
            )
            TextButton(onClick = { showLink = true }) { Text("Pokaż adresy do skopiowania") }
            Button(enabled = !busy, onClick = { sendUrl(guest.url.toString()) }) { Text("Wyślij link") }
            if (guest.direct) OutlinedButton(enabled = !busy, onClick = {
                sendUrl(guest.url.newBuilder().addPathSegment("download").build().toString())
            }) { Text("Wyślij bezpośredni URL pobrania") }
            OutlinedButton(enabled = !busy, onClick = {
                perform("Sprawdź stan linku w Nextcloud.") {
                    withContext(Dispatchers.IO) { browser.revoke(guest.id) }
                    link = null
                    status = "Cofnięto udostępnienie."
                }
            }) { Text("Cofnij dostęp") }
        }
        if (entries.isEmpty() && !busy && status.isEmpty()) Text("Pusty folder")
        entries.take(limit).forEach { item ->
            TextButton(enabled = !busy, onClick = {
                if (item.folder) navigate(path + item.name)
                else { selected = if (selected == item) null else item; password = "" }
            }) { Text(if (item.folder) "Folder • " + item.name else item.name) }
            if (item.folder) TextButton(enabled = !busy, onClick = {
                selected = if (selected == item) null else item
                password = ""
            }) { Text("Udostępnij folder") }
            if (selected == item) {
                if (!item.folder) {
                    OutlinedButton(enabled = !busy, onClick = { open(item.name, false) }) { Text("Otwórz") }
                    OutlinedButton(enabled = !busy, onClick = { open(item.name, true) }) { Text("Udostępnij kopię") }
                    OutlinedButton(enabled = !busy, onClick = { pending = path + item.name; save.launch(item.name) }) { Text("Pobierz") }
                }
                Text("Publiczny link do odczytu • bez hasła każdy z linkiem ma dostęp" +
                    if (item.folder) " do całej zawartości folderu." else " do pliku.")
                Text("Wygaśnięcie o północy według czasu Nextcloud")
                listOf(1 to "Jutro", 2 to "Pojutrze").forEach { (duration, title) ->
                    TextButton(enabled = !busy, onClick = { days = duration }) { Text((if (days == duration) "✓ " else "") + "$title • ${java.time.LocalDate.now().plusDays(duration.toLong())} 00:00") }
                }
                OutlinedTextField(value = password, onValueChange = { password = it }, enabled = !busy,
                    singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text("Hasło gościa (opcjonalne)") })
                Button(enabled = !busy, onClick = {
                    perform("Sprawdź obsługę linków publicznych, datę wygaśnięcia i zasady hasła. Przed ponowieniem sprawdź linki na serwerze.") {
                        link = withContext(Dispatchers.IO) { browser.create(path + item.name, java.time.LocalDate.now().plusDays(days.toLong()), password, item.folder) }
                        linkName = item.name
                        showLink = true
                        password = ""
                        selected = null
                        status = "Link gotowy. Skopiuj go ikoną obok adresu. Wcześniejsze linki możesz cofnąć również w Nextcloud."
                    }
                }) { Text("Utwórz publiczny link do „${item.name}”") }
            }
        }
        if (entries.size > limit) TextButton(onClick = { limit += 30 }) { Text("Pokaż więcej") }
    }
}
