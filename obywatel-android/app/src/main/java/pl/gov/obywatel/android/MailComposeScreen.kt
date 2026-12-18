// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class MailDraft(val to: String = "", val subject: String = "", val text: String = "",
    val replyToMessageId: String? = null, val attachments: List<OutgoingMailAttachment> = emptyList(), val receipts: MailReceiptOptions = MailReceiptOptions(),
    val cc: String = "", val bcc: String = "", val id: String = java.util.UUID.randomUUID().toString())

@Composable
internal fun MailComposeScreen(initial: MailDraft, busy: Boolean, status: String,
    onBack: () -> Unit, onSend: (MailDraft) -> Unit, account: MailAccountConfig? = null,
    autoSaveInitiallyEnabled: Boolean = false,
    onSaveDraft: ((MailDraft, (Boolean) -> Unit) -> Unit)? = null) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var savedBaseline by remember(initial) { mutableStateOf(initial) }
    var confirmExit by remember(initial) { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var attachmentStatus by remember { mutableStateOf("") }
    var saving by remember(initial) { mutableStateOf(false) }
    var exitSaveFailed by remember(initial) { mutableStateOf(false) }
    var automaticSave by remember(initial) { mutableStateOf(autoSaveInitiallyEnabled) }
    var lastFailedDraft by remember(initial) { mutableStateOf<MailDraft?>(null) }
    val interactionBusy = busy || saving
    fun saveDraft(closeAfterSave: Boolean) {
        val save = onSaveDraft ?: return
        if (busy || loading || saving) return
        val submitted = draft
        saving = true
        exitSaveFailed = false
        save(submitted) { saved ->
            saving = false
            if (saved) {
                lastFailedDraft = null
                savedBaseline = submitted
                if (closeAfterSave && draft == submitted) {
                    confirmExit = false
                    onBack()
                }
            } else {
                lastFailedDraft = submitted
                if (closeAfterSave) exitSaveFailed = true
            }
        }
    }
    fun canAutoSave(): Boolean = automaticSave && onSaveDraft != null && !busy && !saving &&
        !loading && !confirm && !confirmExit && draft != savedBaseline && draft != lastFailedDraft

    val autoSaveCandidate = if (canAutoSave()) draft else null
    val currentAutoSave by rememberUpdatedState<(MailDraft) -> Unit>({ expected ->
        if (draft == expected && canAutoSave()) saveDraft(false)
    })
    LaunchedEffect(autoSaveCandidate) {
        if (autoSaveCandidate != null) {
            delay(5000L)
            currentAutoSave(autoSaveCandidate)
        }
    }

    fun requestExit() {
        when (mailDraftExitAction(busy || saving, loading, draft != savedBaseline)) {
            MailDraftExitAction.BLOCK -> Unit
            MailDraftExitAction.EXIT -> onBack()
            MailDraftExitAction.CONFIRM -> {
                exitSaveFailed = false
                confirmExit = true
            }
        }
    }
    BackHandler(enabled = true) { requestExit() }
    var contacts by remember(account) { mutableStateOf<List<MailContact>>(emptyList()) }
    var reloadContacts by remember(account) { mutableStateOf(0) }
    var contactMessage by remember(account) { mutableStateOf("") }
    var refreshing by remember(account) { mutableStateOf(false) }
    LaunchedEffect(account, reloadContacts) {
        if (account == null) return@LaunchedEffect
        if (reloadContacts == 0) contacts = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { MailContactStore.load(context, account) }.getOrDefault(emptyList())
        }
        if (reloadContacts == 0 || !refreshing) return@LaunchedEffect
        try {
            val current = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val native = MailAndroidContacts.read(context)
                MailContactStore.load(context, account).filterNot { it.source == MailAndroidContacts.SOURCE } + native
            }
            contacts = current
            contactMessage = "Odświeżono podpowiedzi dla pól Do, DW i UDW."
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: Exception) {
            contactMessage = "Nie udało się odczytać kontaktów. Sprawdź uprawnienia w ustawieniach Androida."
        } finally {
            refreshing = false
        }
    }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && !loading && draft.attachments.size < 5) {
            loading = true
            val remaining = MAX_ATTACHMENT_BYTES - draft.attachments.sumOf { it.bytes.size }
            scope.launch {
                try {
                    val selected = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                            if (it.moveToFirst()) it.getString(0) else null
                        } ?: "zalacznik"
                        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { readMailBytes(it, remaining) }
                        OutgoingMailAttachment(safeMailFileName(name), bytes, safeMailMimeType(context.contentResolver.getType(uri)))
                    }
                    draft = draft.copy(attachments = draft.attachments + selected)
                    attachmentStatus = ""
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { attachmentStatus = "Nie można dołączyć pliku lub przekroczono limit." }
                finally { loading = false }
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = { requestExit() }, enabled = !interactionBusy && !loading) { Text("‹ Powrót") }
        Text("Nowa wiadomość", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(draft.to, { draft = draft.copy(to = it.take(4096)) }, label = { Text("Do") },
            modifier = Modifier.fillMaxWidth().testTag("mail-compose-to"), enabled = !interactionBusy, singleLine = true)
        if (account != null) {
            TextButton(onClick = {
                refreshing = true
                contactMessage = ""
                reloadContacts++
            }, enabled = !interactionBusy && !refreshing) {
                Text(if (refreshing) "Odświeżanie…" else "Odśwież podpowiedzi z kontaktów Androida")
            }
            if (contactMessage.isNotBlank()) Text(contactMessage)
        }
        val toSuggestions = remember(contacts, draft.to) { mailRecipientSuggestions(contacts, draft.to) }
        toSuggestions.forEach { suggestion ->
            TextButton(onClick = { draft = draft.copy(to = mailApplySuggestion(draft.to, suggestion)) }, enabled = !interactionBusy) { Text(suggestion) }
        }
        CollapsibleGraphicSettingsSection("DW i UDW") {
            OutlinedTextField(draft.cc, { draft = draft.copy(cc = it.take(4096)) }, label = { Text("DW — do wiadomości") },
                modifier = Modifier.fillMaxWidth(), enabled = !interactionBusy, singleLine = true)
            val ccSuggestions = remember(contacts, draft.cc) { mailRecipientSuggestions(contacts, draft.cc) }
            ccSuggestions.forEach { suggestion ->
                TextButton(onClick = { draft = draft.copy(cc = mailApplySuggestion(draft.cc, suggestion)) }, enabled = !interactionBusy) { Text(suggestion) }
            }
            OutlinedTextField(draft.bcc, { draft = draft.copy(bcc = it.take(4096)) }, label = { Text("UDW — ukryta kopia") },
                modifier = Modifier.fillMaxWidth(), enabled = !interactionBusy, singleLine = true)
            val bccSuggestions = remember(contacts, draft.bcc) { mailRecipientSuggestions(contacts, draft.bcc) }
            bccSuggestions.forEach { suggestion ->
                TextButton(onClick = { draft = draft.copy(bcc = mailApplySuggestion(draft.bcc, suggestion)) }, enabled = !interactionBusy) { Text(suggestion) }
            }
        }
        OutlinedTextField(draft.subject, { draft = draft.copy(subject = it.take(1000)) }, label = { Text("Temat") },
            modifier = Modifier.fillMaxWidth(), enabled = !interactionBusy, singleLine = true)
        OutlinedTextField(draft.text, { draft = draft.copy(text = it.take(128 * 1024)) }, label = { Text("Treść") },
            modifier = Modifier.fillMaxWidth(), minLines = 6, enabled = !interactionBusy)
        draft.attachments.forEachIndexed { index, attachment ->
            Row(Modifier.fillMaxWidth()) {
                Text(attachment.name, modifier = Modifier.weight(1f))
                TextButton(onClick = { draft = draft.copy(attachments = draft.attachments.filterIndexed { i, _ -> i != index }) }, enabled = !interactionBusy && !loading) { Text("Usuń") }
            }
        }
        OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !interactionBusy && !loading && draft.attachments.size < 5) { Text("Dodaj załącznik") }
        CollapsibleGraphicSettingsSection("Potwierdzenia wiadomości") {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = draft.receipts.delivery, onCheckedChange = {
                    draft = draft.copy(receipts = draft.receipts.copy(delivery = it))
                }, enabled = !interactionBusy)
                Column(Modifier.weight(1f)) {
                    Text("Automatyczne potwierdzenie dostarczenia")
                    Text("Raport DSN od serwera pocztowego, jeśli jest obsługiwany.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = draft.receipts.read, onCheckedChange = {
                    draft = draft.copy(receipts = draft.receipts.copy(read = it))
                }, enabled = !interactionBusy)
                Column(Modifier.weight(1f)) {
                    Text("Ręczne potwierdzenie odczytania")
                    Text("Prośba MDN do odbiorcy. Może odmówić lub nie otrzymać pytania.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (attachmentStatus.isNotBlank()) Text(attachmentStatus)
        if (interactionBusy || loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
        if (onSaveDraft != null) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = automaticSave, onCheckedChange = { automaticSave = it },
                    enabled = !interactionBusy && !loading)
                Column(Modifier.weight(1f)) {
                    Text("Automatyczny zapis szkicu")
                    Text("Zapis lokalny po 5 sekundach bez zmian. Nie wysyła wiadomości.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            OutlinedButton(onClick = { saveDraft(false) }, enabled = !interactionBusy && !loading,
                modifier = Modifier.fillMaxWidth()) { Text("Zapisz szkic lokalnie") }
        }
        Button(onClick = { confirm = true }, enabled = !interactionBusy && !loading && listOf(draft.to, draft.cc, draft.bcc).any { it.isNotBlank() },
            modifier = Modifier.fillMaxWidth()) { Text("Wyślij") }
    }
    if (confirmExit) AlertDialog(
        onDismissRequest = { if (!busy && !saving && !loading) confirmExit = false },
        title = { Text("Niezapisane zmiany") },
        text = {
            Text(when {
                saving -> "Zapisywanie szkicu…"
                exitSaveFailed -> "Nie zapisano szkicu. Spróbuj ponownie albo kontynuuj edycję."
                onSaveDraft != null -> "Zapisz szkic lokalnie przed wyjściem, odrzuć zmiany albo kontynuuj edycję."
                else -> "Możesz odrzucić zmiany lub kontynuować edycję."
            })
        },
        confirmButton = {
            Column {
                if (onSaveDraft != null) TextButton(onClick = { saveDraft(true) }, enabled = !interactionBusy && !loading) {
                    Text("Zapisz i wyjdź")
                }
                TextButton(onClick = { if (!busy && !saving && !loading) { confirmExit = false; onBack() } },
                    enabled = !interactionBusy && !loading) {
                    Text("Odrzuć zmiany")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!busy && !saving && !loading) confirmExit = false },
                enabled = !interactionBusy && !loading) { Text("Kontynuuj edycję") }
        }
    )
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("Potwierdź wysłanie") }, text = { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Odbiorca: " + draft.to)
            if (draft.cc.isNotBlank()) Text("DW: " + draft.cc)
            if (draft.bcc.isNotBlank()) Text("UDW: " + draft.bcc)
            if (draft.receipts.delivery) Text("Żądanie raportu dostarczenia (DSN)")
            if (draft.receipts.read) Text("Prośba o potwierdzenie odczytania (MDN)")
        } },
        confirmButton = { TextButton(onClick = { confirm = false; onSend(draft) }) { Text("Wyślij wiadomość") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Anuluj") } })
}
