// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Local metadata only. The record contains text but the preview projects only its subject.
 * Attachment chunks are not loaded. Refresh reconciles interrupted records but never initiates SMTP.
 */
@Composable
internal fun MailOutboxScreen(account: MailAccountConfig, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val binding = remember(account) {
        runCatching { account.validated().takeIf { it.smtpHost.isNotBlank() }?.let {
            mailOutboxBinding(it.address, it.login, it.smtpHost, it.smtpPort, it.smtpStartTls)
        } }.getOrNull()
    }
    var rows by remember(account) { mutableStateOf<List<MailOutboxPreview>>(emptyList()) }
    var busy by remember(account) { mutableStateOf(true) }
    var error by remember(account) { mutableStateOf("") }
    var recoveryNotice by remember(account) { mutableStateOf("") }
    var actionNotice by remember(account) { mutableStateOf("") }
    var refresh by remember(account) { mutableStateOf(0) }
    LaunchedEffect(account, refresh) {
        busy = true
        error = ""
        recoveryNotice = ""
        try {
            val result = withContext(Dispatchers.IO) {
                val config = account.validated()
                val notice = mailOutboxRecoveryNotice { MailOutboxQueue.recoverInterrupted(context, config) }
                val prefix = "outbox-payload:" + config.cacheIdentity() + ":"
                val previews = mailSortOutboxPreviews(MailOutboxLedger.list(context, config).map { record ->
                    val metadata = try {
                        MailIndexStore.readRecord(context, prefix + record.draftId, "payload")
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { null }
                    mailOutboxPreview(record, metadata)
                })
                notice to previews
            }
            recoveryNotice = result.first
            rows = result.second
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            rows = emptyList()
            error = "Nie można odczytać rejestru."
        } finally { busy = false }
    }
    BackHandler(enabled = busy) { /* Do not leave an active local operation. */ }
    MailOutboxContent(rows, busy, error, onRefresh = { refresh++ }, onBack = onBack,
        recoveryNotice = recoveryNotice, actionNotice = actionNotice, currentBinding = binding,
        onAction = { observed, action ->
            val row = rows.firstOrNull { it.record == observed }
            if (!busy && row != null && action in mailOutboxUiActions(observed, binding, row.subject != null)) {
                busy = true
                actionNotice = ""
                scope.launch {
                    try {
                        actionNotice = withContext(Dispatchers.IO) {
                            when (action) {
                                MailOutboxUiAction.SEND -> when (val execution = MailOutboxSender.submit(context, account,
                                    MailAccountStore.password(context, account).orEmpty(), observed.draftId, observed.revision)) {
                                    is MailOutboxExecution.Recorded -> when (val attempt = execution.attempt) {
                                        is MailSmtpAttempt.Accepted -> attempt.result.summary()
                                        is MailSmtpAttempt.Failed -> mailOutboxStateLabel(execution.record.state)
                                    }
                                    MailOutboxExecution.NotClaimed -> "Nie rozpoczęto nowej transmisji. Sprawdź odświeżony stan."
                                    MailOutboxExecution.Unconfirmed -> "Wynik niepotwierdzony. Nie ponawiaj bez sprawdzenia folderu Wysłane."
                                }
                                MailOutboxUiAction.REQUEUE, MailOutboxUiAction.CANCEL -> {
                                    val localAction = if (action == MailOutboxUiAction.REQUEUE) MailOutboxUserAction.REQUEUE
                                        else MailOutboxUserAction.CANCEL
                                    val result = MailOutboxQueue.applyUserAction(context, account, observed, localAction)
                                    result?.let { mailOutboxStateLabel(it.state) + ". Nie rozpoczęto transmisji." }
                                        ?: "Stan zmienił się lub kolejka jest zajęta. Sprawdź odświeżony stan."
                                }
                            }
                        }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) {
                        actionNotice = "Nie potwierdzono operacji. Sprawdź odświeżony stan przed kolejnym działaniem."
                    } finally {
                        refresh++
                    }
                }
            }
        })
}

@Composable
internal fun MailOutboxContent(rows: List<MailOutboxPreview>, busy: Boolean, error: String,
    onRefresh: () -> Unit, onBack: () -> Unit, recoveryNotice: String = "",
    actionNotice: String = "", currentBinding: String? = null,
    onAction: ((MailOutboxRecord, MailOutboxUiAction) -> Unit)? = null) {
    var pending by remember { mutableStateOf<Pair<MailOutboxPreview, MailOutboxUiAction>?>(null) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack, enabled = !busy) { Text("Wróć") }
            TextButton(onClick = onRefresh, enabled = !busy) { Text("Odśwież") }
        }
        Text("Skrzynka nadawcza", style = MaterialTheme.typography.titleLarge)
        Text("Lokalny rejestr operacji. Akceptacja SMTP nie oznacza doręczenia.",
            style = MaterialTheme.typography.bodySmall)
        if (recoveryNotice.isNotBlank()) Text(recoveryNotice, style = MaterialTheme.typography.bodySmall)
        if (actionNotice.isNotBlank()) Text(actionNotice, style = MaterialTheme.typography.bodySmall)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        else if (!busy && rows.isEmpty()) Text("Brak wiadomości w kolejce.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rows, key = { it.record.draftId }) { row ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(row.subject?.ifBlank { "(Bez tematu)" } ?: "Podgląd niedostępny",
                            style = MaterialTheme.typography.titleMedium, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        Text(mailOutboxStateLabel(row.record.state), style = MaterialTheme.typography.bodyMedium,
                            color = if (row.record.state == MailOutboxState.UNCERTAIN)
                                MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        Text("Identyfikator: " + row.record.draftId.take(8) + " • rewizja " + row.record.revision,
                            style = MaterialTheme.typography.bodySmall)
                        if (onAction != null) {
                            mailOutboxUiActions(row.record, currentBinding, row.subject != null).forEach { action ->
                                TextButton(onClick = { pending = row to action }, enabled = !busy) {
                                    Text(mailOutboxUiActionLabel(action))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    pending?.let { (row, action) ->
        val permitted = !busy && rows.any { it == row } &&
            action in mailOutboxUiActions(row.record, currentBinding, row.subject != null)
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(mailOutboxUiActionLabel(action) + "?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row.subject?.ifBlank { "(Bez tematu)" } ?: "Identyfikator: " + row.record.draftId.take(8))
                    Text(when (action) {
                        MailOutboxUiAction.SEND -> "Rozpocząć jedną próbę nadania zatwierdzonej kopii?"
                        MailOutboxUiAction.REQUEUE -> "Przywrócić wiadomość do kolejki? Nie rozpocznie to nadawania."
                        MailOutboxUiAction.CANCEL -> "Anulować oczekującą wiadomość bez usuwania zapisanej kopii?"
                    })
                }
            },
            confirmButton = {
                TextButton(enabled = permitted, onClick = {
                    pending = null
                    if (permitted) onAction?.invoke(row.record, action)
                }) { Text("Potwierdź") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Nie teraz") } }
        )
    }
}

private fun mailOutboxUiActionLabel(action: MailOutboxUiAction): String = when (action) {
    MailOutboxUiAction.SEND -> "Wyślij"
    MailOutboxUiAction.REQUEUE -> "Przywróć do kolejki"
    MailOutboxUiAction.CANCEL -> "Anuluj wiadomość"
}
