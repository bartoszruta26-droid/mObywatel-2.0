// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
internal fun MailInboxScreen(onBack: () -> Unit) = MailInboxScreen(false, onBack)

@Composable
internal fun MailInboxScreen(syncOnOpen: Boolean, onBack: () -> Unit) {
    var refreshRequested by remember { mutableStateOf(syncOnOpen) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var account by remember { mutableStateOf<MailAccountConfig?>(null) }
    var snapshot by remember { mutableStateOf(MailSnapshot()) }
    var folder by remember { mutableStateOf<String?>(null) }
    var foldersOpen by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var contactsOpen by remember { mutableStateOf(false) }
    var outboxOpen by remember { mutableStateOf(false) }
    var contactHistory by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var allFolders by remember { mutableStateOf(false) }
    val viewPreferences = rememberMailInboxViewPreferences()
    var orderMenu by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<MailHeader?>(null) }
    var body by remember { mutableStateOf<MailBody?>(null) }
    var draft by remember { mutableStateOf<MailDraft?>(null) }
    var savedDrafts by remember { mutableStateOf<List<MailDraft>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Odczytywanie lokalnej poczty…") }
    var recoveryNotice by remember { mutableStateOf("") }
    var moveOpen by remember { mutableStateOf(false) }
    var attachmentList by remember { mutableStateOf<List<MailAttachmentEntry>?>(null) }
    var downloadTarget by remember { mutableStateOf<Pair<MailHeader, MailAttachmentEntry>?>(null) }
    val saveAttachment = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val target = downloadTarget
        downloadTarget = null
        val config = account
        if (uri != null && target != null && config != null) {
            scope.launch {
                busy = true
                try {
                    withContext(Dispatchers.IO) {
                        MailImapRepository.downloadAttachment(context, config, MailAccountStore.password(context, config).orEmpty(),
                            target.first, target.second.id, uri)
                    }
                    status = "Zapisano załącznik."
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { status = "Nie zapisano załącznika. Sprawdź połączenie i rozmiar pliku." }
                finally { busy = false }
            }
        }
    }

    var historyJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var historyMenu by remember { mutableStateOf(false) }

    suspend fun synchronize(config: MailAccountConfig, target: String?, everyFolder: Boolean = false, older: Boolean = false, fullHistory: Boolean = false) {
        val syncJob = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
        historyJob = syncJob
        busy = true
        status = if (fullHistory) "Pobieranie pełnej historii nagłówków — zapis po każdej partii…" else if (everyFolder) "Synchronizacja wszystkich folderów…" else "Synchronizacja nagłówków…"
        try {
            val result = withContext(Dispatchers.IO) {
                val syncContext = kotlinx.coroutines.currentCoroutineContext()
                val password = MailAccountStore.password(context, config).orEmpty()
                MailImapRepository.sync(context, config, password, target, everyFolder, older, fullHistory,
                    onFolder = { index, total, path ->
                        scope.launch(Dispatchers.Main.immediate) {
                            if (historyJob === syncJob) status = "Folder $index/$total • $path"
                        }
                    }) {
                    syncContext.ensureActive()
                }
            }
            snapshot = result
            folder = target?.takeIf { id -> result.folders.any { it.path == id } }
                ?: result.folders.firstOrNull { it.role == "inbox" }?.path ?: result.folders.firstOrNull()?.path
            status = "Zsynchronizowano: " + DateFormat.getDateTimeInstance().format(Date(result.updated))
        } catch (cancelled: CancellationException) {
            if (fullHistory || everyFolder) {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    runCatching { MailImapRepository.load(context, config) }.getOrNull()
                }?.let { snapshot = it }
                status = "Przerwano pobieranie. Zapisane partie pozostają w archiwum."
            }
            else status = "Przerwano synchronizację."
            throw cancelled
        }
        catch (failure: Exception) {
            withContext(Dispatchers.IO) { runCatching { MailImapRepository.load(context, config) }.getOrNull() }?.let { snapshot = it }
            status = incomingMailFailureMessage(failure) + " Zachowano zapisaną listę."
        }
        finally { historyJob = null; busy = false }
    }

    LaunchedEffect(settings) {
        if (settings) return@LaunchedEffect
        recoveryNotice = ""
        busy = true
        try {
            val result = withContext(Dispatchers.IO) {
                val config = MailAccountStore.load(context)
                val cached = config?.let { MailImapRepository.load(context, it) } ?: MailSnapshot()
                val notice = config?.let {
                    mailOutboxRecoveryNotice { MailOutboxQueue.recoverInterrupted(context, it) }
                }.orEmpty()
                Triple(config, cached, notice)
            }
            account = result.first
            snapshot = result.second
            recoveryNotice = result.third
            folder = snapshot.folders.firstOrNull { it.role == "inbox" }?.path ?: snapshot.folders.firstOrNull()?.path
            selected = null; body = null; query = ""; orderMenu = false
            val config = account
            status = when {
                config == null -> "Skonfiguruj konto pocztowe."
                config.imapHost.isBlank() && config.pop3Host.isBlank() -> "Uzupełnij serwer IMAP lub POP3 w ustawieniach konta."
                snapshot.updated > 0 -> "Pamięć lokalna: " + DateFormat.getDateTimeInstance().format(Date(snapshot.updated))
                else -> "Brak lokalnej listy wiadomości."
            }
            if (config != null && (config.imapHost.isNotBlank() || config.pop3Host.isNotBlank()) && (refreshRequested || snapshot.updated == 0L)) {
                refreshRequested = false
                synchronize(config, null)
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Nie można odczytać lokalnej konfiguracji lub pamięci poczty." }
        finally { busy = false }
    }

    fun openMessage(header: MailHeader) {
        val config = account ?: return
        selected = header
        attachmentList = null
        body = null
        busy = true
        status = "Odczytywanie wiadomości…"
        scope.launch {
            try {
                body = withContext(Dispatchers.IO) {
                    MailImapRepository.read(context, config, MailAccountStore.password(context, config).orEmpty(), header)
                }
                status = ""
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { status = "Treść nie jest dostępna. Sprawdź połączenie lub odśwież folder." }
            finally { busy = false }
        }
    }

    BackHandler(enabled = settings || contactsOpen || outboxOpen || selected != null || draft != null || busy) {
        if (!busy) {
            if (settings) settings = false
            else if (contactsOpen) contactsOpen = false
            else if (outboxOpen) outboxOpen = false
            else if (draft != null) draft = null
            else { selected = null; body = null; status = "" }
        }
    }
    if (settings) {
        MailSettingsScreen(onBack = { settings = false })
        return
    }

    if (outboxOpen && account != null) {
        MailOutboxScreen(requireNotNull(account), onBack = { outboxOpen = false })
        return
    }

    if (contactsOpen && account != null) {
        MailContactsScreen(requireNotNull(account), onBack = { contactsOpen = false },
            onCompose = { address -> contactsOpen = false; draft = MailDraft(to = address); status = "" },
            onHistory = { address -> contactsOpen = false; contactHistory = address; query = ""; allFolders = true })
        return
    }

    draft?.let { current ->
        MailComposeScreen(current, busy, status, account = account, onBack = { draft = null; status = "" },
            autoSaveInitiallyEnabled = account != null,
            onSaveDraft = if (account == null) null else { outgoing, onComplete ->
                val config = account
                if (config == null) onComplete(false)
                else {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { MailDraftStore.save(context, config, outgoing) }
                            status = "Zapisano szyfrowany szkic."
                            onComplete(true)
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) {
                            status = "Nie zapisano szkicu."
                            onComplete(false)
                        } finally { busy = false }
                    }
                }
            }, onSend = { outgoing ->
            val config = account ?: return@MailComposeScreen
            busy = true
            status = "Wysyłanie wiadomości…"
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        mailSubmitApprovedDraft(
                            enqueue = { MailOutboxQueue.enqueue(context, config, outgoing) },
                            submit = { record ->
                                MailOutboxSender.submit(context, config, MailAccountStore.password(context, config).orEmpty(),
                                    record.draftId, record.revision)
                            }
                        )
                    }
                    draft = null
                    status = when (val execution = result.execution) {
                        is MailOutboxExecution.Recorded -> when (val attempt = execution.attempt) {
                            is MailSmtpAttempt.Accepted -> attempt.result.summary()
                            is MailSmtpAttempt.Failed -> mailOutboxStateLabel(result.record.state) + ". Sprawdź skrzynkę nadawczą."
                        }
                        MailOutboxExecution.NotClaimed -> "Nie rozpoczęto nowej transmisji. Sprawdź skrzynkę nadawczą."
                        MailOutboxExecution.Unconfirmed -> "Nie potwierdzono wyniku. Nie ponawiaj bez sprawdzenia skrzynki nadawczej i folderu Wysłane."
                        null -> mailOutboxStateLabel(result.record.state) + ". Nie rozpoczęto nowej transmisji."
                    }
                    // Retain a draft after a failed or uncertain attempt. The original ID
                    // remains bound to its immutable queued copy and cannot be silently replaced.
                    if (result.accepted) {
                        val cleaned = withContext(Dispatchers.IO) { runCatching { MailDraftStore.remove(context, config, outgoing.id) }.isSuccess }
                        if (!cleaned) status += " Nie usunięto lokalnego szkicu."
                    }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { status = "Nie potwierdzono zapisu do kolejki. Sprawdź skrzynkę nadawczą przed ponowną próbą." }
                finally { busy = false }
            }
        })
        return
    }

    val message = selected
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (message != null) { selected = null; body = null; status = "" } else onBack() }, enabled = !busy) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Wróć")
            }
            Column(Modifier.weight(1f)) {
                Text(if (message == null) "Poczta elektroniczna" else "Wiadomość", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(account?.address.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (message == null) {
                IconButton(onClick = { draft = MailDraft(); status = "" }, enabled = !busy && account != null) { Icon(Icons.Default.Edit, contentDescription = "Napisz wiadomość") }
                IconButton(onClick = { account?.let { config -> scope.launch { synchronize(config, folder) } } }, enabled = !busy && account != null) {
                    Icon(Icons.Default.Refresh, contentDescription = "Synchronizuj")
                }
                IconButton(onClick = { contactsOpen = true }, enabled = !busy && account != null) { Icon(Icons.Default.Person, contentDescription = "Kontakty") }
                IconButton(onClick = { viewPreferences.reset(); settings = true }, enabled = !busy) { Icon(Icons.Default.Settings, contentDescription = "Ustawienia poczty") }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (historyJob != null) OutlinedButton(onClick = { historyJob?.cancel() }, modifier = Modifier.fillMaxWidth()) { Text("Przerwij synchronizację") }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (message == null && recoveryNotice.isNotBlank()) Text(recoveryNotice, style = MaterialTheme.typography.bodySmall)
        if (message != null) {
            var actionsOpen by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(enabled = !busy, onClick = { actionsOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("Działania wiadomości ⌄") }
                DropdownMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }) {
                    listOf(false to "Odpowiedz", true to "Odpowiedz wszystkim").forEach { (all, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            actionsOpen = false
                            draft = mailReplyDraft(message, account?.address.orEmpty(), all)
                            status = ""
                        })
                    }
                    DropdownMenuItem(text = { Text("Przekaż dalej (tekst)") }, enabled = body != null, onClick = {
                        actionsOpen = false
                        body?.let { draft = mailForwardDraft(message, it); status = "" }
                    })
                    DropdownMenuItem(text = { Text("Przekaż dalej z załącznikami") }, enabled = body != null, onClick = {
                        actionsOpen = false
                        val config = account
                        val preview = body
                        if (config != null && preview != null) {
                            busy = true
                            status = "Pobieranie oryginalnych załączników…"
                            scope.launch {
                                try {
                                    val files = withContext(Dispatchers.IO) {
                                        MailImapRepository.forwardAttachments(config, MailAccountStore.password(context, config).orEmpty(), message)
                                    }
                                    draft = mailForwardDraft(message, preview).copy(attachments = files)
                                    status = ""
                                } catch (cancelled: CancellationException) { throw cancelled }
                                catch (_: Exception) { status = "Nie pobrano załączników. Sprawdź połączenie i limit 5 plików / 16 MiB." }
                                finally { busy = false }
                            }
                        }
                    })
                    DropdownMenuItem(text = { Text(if (message.seen) "Oznacz jako nieprzeczytaną" else "Oznacz jako przeczytaną") }, onClick = {
                        actionsOpen = false
                        val config = account
                        if (config != null) {
                            busy = true
                            scope.launch {
                                try {
                                    val next = withContext(Dispatchers.IO) {
                                        MailImapRepository.setSeen(context, config, MailAccountStore.password(context, config).orEmpty(), message, !message.seen)
                                    }
                                    snapshot = next
                                    selected = next.headers.firstOrNull { it.key == message.key } ?: message.copy(seen = !message.seen)
                                    status = "Zapisano oznaczenie wiadomości."
                                } catch (cancelled: CancellationException) { throw cancelled }
                                catch (_: Exception) { status = "Nie zapisano oznaczenia." }
                                finally { busy = false }
                            }
                        }
                    })
                    if (message.popUid.isEmpty()) DropdownMenuItem(text = { Text("Przenieś") }, onClick = { actionsOpen = false; moveOpen = true })
                }
            }
            if (moveOpen) {
                AlertDialog(onDismissRequest = { moveOpen = false }, title = { Text("Przenieś wiadomość") },
                    text = {
                        Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                            snapshot.folders.filter { it.path != message.folder }.forEach { destination ->
                                TextButton(onClick = {
                                    moveOpen = false
                                    val config = account ?: return@TextButton
                                    busy = true
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                MailImapRepository.move(context, config, MailAccountStore.password(context, config).orEmpty(), message, destination.path)
                                            }
                                            selected = null; body = null
                                            synchronize(config, message.folder)
                                        } catch (cancelled: CancellationException) { throw cancelled }
                                        catch (_: Exception) { status = "Nie potwierdzono przeniesienia. Serwer musi obsługiwać IMAP MOVE." }
                                        finally { busy = false }
                                    }
                                }) { Text(mailFolderLabel(destination) + " • " + destination.path) }
                            }
                        }
                    }, confirmButton = { TextButton(onClick = { moveOpen = false }) { Text("Anuluj") } })
            }
            ElevatedCard(Modifier.fillMaxWidth().weight(1f)) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(message.subject.ifBlank { "(Bez tematu)" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Od: " + message.sender, style = MaterialTheme.typography.bodyMedium)
                    TextButton(enabled = !busy, onClick = {
                        val config = account ?: return@TextButton
                        busy = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    val contact = MailContactCodec.fromSender(message.sender)
                                    MailContactStore.add(context, config, listOf(contact))
                                }
                                status = "Zapisano nadawcę w kontaktach."
                            } catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { status = "Nie można zapisać nadawcy." }
                            finally { busy = false }
                        }
                    }) { Text("Zapisz nadawcę jako kontakt") }
                    Text("Do: " + message.recipient, style = MaterialTheme.typography.bodySmall)
                    if (message.cc.isNotBlank()) Text("DW: " + message.cc, style = MaterialTheme.typography.bodySmall)
                    if (message.date > 0) Text(DateFormat.getDateTimeInstance().format(Date(message.date)), style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    OutlinedButton(enabled = !busy, onClick = {
                        val config = account ?: return@OutlinedButton
                        busy = true
                        scope.launch {
                            try {
                                attachmentList = withContext(Dispatchers.IO) {
                                    MailImapRepository.listAttachments(config, MailAccountStore.password(context, config).orEmpty(), message)
                                }
                                status = ""
                            } catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { status = "Nie udało się odczytać załączników." }
                            finally { busy = false }
                        }
                    }) { Text("Pokaż załączniki") }
                    attachmentList?.let { files ->
                        if (files.isEmpty()) Text("Brak dostępnych załączników.")
                        files.forEach { attachment ->
                            OutlinedButton(enabled = !busy, onClick = {
                                downloadTarget = message to attachment
                                saveAttachment.launch(attachment.name)
                            }, modifier = Modifier.fillMaxWidth()) { Text("Zapisz: " + attachment.name) }
                        }
                    }
                    body?.let {
                        if (it.truncated) Text("Podgląd ograniczony — wiadomość może zawierać dalszą treść.", style = MaterialTheme.typography.labelMedium)
                        key(message) {
                            ReadingAction("Podgląd wiadomości", it.text, it.truncated)
                            MaterialAssistant(it.text) { suggestion ->
                                draft = mailReplyDraft(message, account?.address.orEmpty(), false).copy(text = suggestion)
                                status = "Szkic AI. Sprawdź adresata i treść przed wysłaniem."
                            }
                        }
                        Text(it.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            return@Column
        }
        if (account == null) {
            Button(onClick = { viewPreferences.reset(); settings = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Skonfiguruj konto") }
            return@Column
        }

        OutlinedButton(onClick = { outboxOpen = true }, enabled = !busy,
            modifier = Modifier.fillMaxWidth()) { Text("Skrzynka nadawcza") }
        OutlinedButton(onClick = {
            val config = account
            if (config != null) {
                busy = true
                scope.launch {
                    try {
                        savedDrafts = withContext(Dispatchers.IO) { MailDraftStore.load(context, config) }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { status = "Nie można odczytać szkiców." }
                    finally { busy = false }
                }
            }
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Szkice lokalne") }
        savedDrafts?.let { drafts ->
            AlertDialog(onDismissRequest = { savedDrafts = null }, title = { Text("Szkice lokalne") },
                text = { Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    if (drafts.isEmpty()) Text("Brak szkiców.")
                    drafts.forEach { saved ->
                        TextButton(onClick = {
                            savedDrafts = null
                            val config = account
                            if (config != null) {
                                busy = true
                                scope.launch {
                                    try {
                                        draft = withContext(Dispatchers.IO) { MailDraftStore.open(context, config, saved.id) }
                                        status = ""
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (_: Exception) { status = "Nie można odtworzyć szkicu wraz z załącznikami." }
                                    finally { busy = false }
                                }
                            }
                        }) {
                            Text(saved.subject.ifBlank { "(Bez tematu)" })
                        }
                    }
                } }, confirmButton = { TextButton(onClick = { savedDrafts = null }) { Text("Zamknij") } })
        }
        val folderCounts = remember(snapshot.headers) { mailFolderCounts(snapshot.headers) }
        val currentFolder = snapshot.folders.firstOrNull { it.path == folder }
        MoreTileSurface {
            MoreTileHeading(currentFolder?.let { mailFolderLabel(it) } ?: "Foldery",
                "Odebrane, wysłane, archiwum, spam, kosz i podfoldery",
                modifier = Modifier.clickable(enabled = !busy) { foldersOpen = !foldersOpen },
                leading = { Icon(Icons.Default.Folder, contentDescription = null) },
                trailing = { Text(if (foldersOpen) "Zwiń ⌃" else "Rozwiń ⌄") })
            if (foldersOpen) {
                Column(Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()).padding(8.dp)) {
                    snapshot.folders.forEach { entry ->
                        val counts = folderCounts[entry.path] ?: MailFolderCounts(0, 0)
                        Row(Modifier.fillMaxWidth().clickable(enabled = !busy) {
                            folder = entry.path; allFolders = false; contactHistory = null; foldersOpen = false
                            if (entry.syncedAt == 0L) account?.let { config -> scope.launch { synchronize(config, entry.path) } }
                        }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(mailFolderLabel(entry), fontWeight = if (folder == entry.path) FontWeight.Bold else FontWeight.Normal)
                                Text(entry.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(if (entry.syncedAt == 0L) "Nie pobrano" else "${counts.unread} nieprzecz. / ${counts.total}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = { account?.let { config -> scope.launch { synchronize(config, folder, everyFolder = true) } } },
            enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Sync, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Synchronizuj wszystkie foldery")
        }
        Box {
            OutlinedButton(onClick = { historyMenu = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Pobierz pełną historię nagłówków")
            }
            DropdownMenu(expanded = historyMenu, onDismissRequest = { historyMenu = false }) {
                listOf(false to "Bieżący folder", true to "Wszystkie foldery").forEach { (every, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = {
                        historyMenu = false
                        account?.let { config ->
                            scope.launch { synchronize(config, folder, everyFolder = every, fullHistory = true) }
                        }
                    })
                }
            }
        }
        OutlinedTextField(query, { query = it.take(256) }, singleLine = true,
            label = { Text("Szukaj wiadomości") }, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Wyczyść") } },
            modifier = Modifier.fillMaxWidth().testTag("mail-search"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(allFolders, { allFolders = it })
            Text("Szukaj we wszystkich pobranych folderach", style = MaterialTheme.typography.bodySmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(viewPreferences.unreadOnly, { viewPreferences.unreadOnly = it }, modifier = Modifier.testTag("mail-unread-only"))
            Text("Tylko nieprzeczytane", style = MaterialTheme.typography.bodySmall)
        }
        contactHistory?.let { address ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Historia: $address", modifier = Modifier.weight(1f))
                TextButton(onClick = { contactHistory = null }) { Text("Wyczyść") }
            }
        }
        val filtered = remember(snapshot.headers, folder, query, allFolders, contactHistory, viewPreferences.unreadOnly) {
            filterMailHeaders(snapshot.headers, folder, query, allFolders, contactHistory, viewPreferences.unreadOnly)
        }
        val visible = remember(filtered, viewPreferences.order) { orderMailHeaders(filtered, viewPreferences.order) }
        Text("${visible.size} zapisanych wiadomości • ${visible.count { !it.seen }} nieprzeczytanych",
            style = MaterialTheme.typography.labelMedium)
        Text("Liczniki dotyczą pamięci lokalnej, nie całej skrzynki na serwerze.", style = MaterialTheme.typography.bodySmall)
        if (viewPreferences.unreadOnly) TextButton(onClick = { viewPreferences.unreadOnly = false }) { Text("Pokaż również przeczytane") }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Box {
                    OutlinedButton(onClick = { orderMenu = true }, modifier = Modifier.fillMaxWidth().testTag("mail-sort")) {
                        Text("Kolejność: ${viewPreferences.order.label}")
                    }
                    DropdownMenu(expanded = orderMenu, onDismissRequest = { orderMenu = false }) {
                        MailInboxOrder.entries.forEach { order ->
                            DropdownMenuItem(text = { Text(order.label) }, onClick = {
                                viewPreferences.order = order; orderMenu = false
                            })
                        }
                    }
                }
            }
            if (visible.isEmpty()) item { Text(if (viewPreferences.unreadOnly) "Brak nieprzeczytanych wiadomości pasujących do filtra w pamięci lokalnej." else "Brak wiadomości w pamięci lokalnej lub brak wyników. Użyj synchronizacji.", style = MaterialTheme.typography.bodyMedium) }
            item {
                OutlinedButton(onClick = { account?.let { config -> scope.launch { synchronize(config, folder, older = true) } } },
                    enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Pobierz starsze wiadomości") }
            }
            items(visible, key = { it.key }) { header ->
                Card(Modifier.fillMaxWidth().clickable(enabled = !busy) { openMessage(header) },
                    colors = CardDefaults.cardColors(containerColor = if (header.seen) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                Text(header.sender.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(header.sender.ifBlank { "Nieznany nadawca" }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                            Text(header.subject.ifBlank { "(Bez tematu)" }, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = if (header.seen) FontWeight.Normal else FontWeight.Bold)
                            if (allFolders) Text(header.folder, style = MaterialTheme.typography.labelSmall)
                        }
                        if (header.date > 0) Text(DateFormat.getDateInstance(DateFormat.SHORT).format(Date(header.date)), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

internal fun mailFolderLabel(folder: MailFolderEntry): String = when (folder.role) {
    "inbox" -> "Odebrane"
    "sent" -> "Wysłane"
    "drafts" -> "Szkice"
    "archive" -> "Archiwum"
    "spam" -> "Spam"
    "trash" -> "Kosz"
    else -> folder.label
}
