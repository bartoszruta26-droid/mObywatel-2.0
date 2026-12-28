// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.ClipData
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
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
    val scope = rememberCoroutineScope()
    var path by remember { mutableStateOf(emptyList<String>()) }
    var entries by remember { mutableStateOf(emptyList<CloudEntry>()) }
    var selected by remember { mutableStateOf<CloudEntry?>(null) }
    var pending by remember { mutableStateOf<List<String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var limit by remember { mutableIntStateOf(30) }
    var password by remember { mutableStateOf("") }
    var days by remember { mutableIntStateOf(1) }
    var link by remember { mutableStateOf<GuestUrl?>(null) }
    var linkName by remember { mutableStateOf("") }

    fun perform(failure: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = ""
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: java.nio.file.FileAlreadyExistsException) { status = "Plik już istnieje. Zmień nazwę przed wysłaniem." }
            catch (_: Exception) { status = failure }
            finally { busy = false }
        }
    }

    suspend fun refresh(next: List<String>) {
        entries = withContext(Dispatchers.IO) { browser.list(next) }
        path = next
        selected = null
        password = ""
        limit = 30
    }
    fun navigate(next: List<String>) = perform("Nie udało się odczytać folderu.") { refresh(next) }
    LaunchedEffect(browser) { navigate(emptyList()) }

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
        val uri = FileProvider.getUriForFile(context, context.packageName + ".nextcloudfiles", file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        val intent = if (send) Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            else Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
        intent.clipData = ClipData.newRawUri(name, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, name))
    }

    fun sendUrl(url: String) = perform("Brak aplikacji do udostępniania.") {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, url), "Wyślij link"))
    }

    Column {
        Text("Folder /" + path.joinToString("/"))
        if (busy) LinearProgressIndicator()
        if (status.isNotEmpty()) Text(status)
        if (path.isNotEmpty()) OutlinedButton(enabled = !busy, onClick = { navigate(path.dropLast(1)) }) { Text("Folder wyżej") }
        OutlinedButton(enabled = !busy, onClick = { navigate(path) }) { Text("Odśwież") }
        Button(enabled = !busy, onClick = { pending = path; upload.launch(arrayOf("*/*")) }) { Text("Wyślij plik do tego folderu") }

        link?.let { guest ->
            Text("Link do „$linkName” ważny do " + guest.expires + " (czas Nextcloud)")
            SelectionContainer { Text(guest.url.toString()) }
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
                Text("Data wygaśnięcia według Nextcloud. Dokładną godzinę poda serwer.")
                listOf(0 to "Dzisiaj", 1 to "Za 1 dzień", 3 to "Za 3 dni", 7 to "Za 7 dni").forEach { (duration, title) ->
                    TextButton(enabled = !busy, onClick = { days = duration }) { Text(if (days == duration) "✓ $title" else title) }
                }
                OutlinedTextField(value = password, onValueChange = { password = it }, enabled = !busy,
                    singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text("Hasło gościa (opcjonalne)") })
                Button(enabled = !busy, onClick = {
                    perform("Sprawdź obsługę linków publicznych, datę wygaśnięcia i zasady hasła. Przed ponowieniem sprawdź linki na serwerze.") {
                        link = withContext(Dispatchers.IO) { browser.create(path + item.name, java.time.LocalDate.now().plusDays(days.toLong()), password, item.folder) }
                        linkName = item.name
                        password = ""
                        selected = null
                        status = "Link gotowy u góry listy. Wcześniejsze linki możesz cofnąć również w Nextcloud."
                    }
                }) { Text("Utwórz publiczny link do „${item.name}”") }
            }
        }
        if (entries.size > limit) TextButton(onClick = { limit += 30 }) { Text("Pokaż więcej") }
    }
}
