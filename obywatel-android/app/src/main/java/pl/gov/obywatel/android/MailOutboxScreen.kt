// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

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
import kotlinx.coroutines.withContext

/** Local metadata only. The record contains text but the preview projects only its subject.
 * Attachment chunks are not loaded. Refresh reconciles interrupted records but never initiates SMTP.
 */
@Composable
internal fun MailOutboxScreen(account: MailAccountConfig, onBack: () -> Unit) {
    val context = LocalContext.current
    var rows by remember(account) { mutableStateOf<List<MailOutboxPreview>>(emptyList()) }
    var busy by remember(account) { mutableStateOf(true) }
    var error by remember(account) { mutableStateOf("") }
    var recoveryNotice by remember(account) { mutableStateOf("") }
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
    MailOutboxContent(rows, busy, error, onRefresh = { refresh++ }, onBack = onBack, recoveryNotice = recoveryNotice)
}

@Composable
internal fun MailOutboxContent(rows: List<MailOutboxPreview>, busy: Boolean, error: String,
    onRefresh: () -> Unit, onBack: () -> Unit, recoveryNotice: String = "") {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text("Wróć") }
            TextButton(onClick = onRefresh, enabled = !busy) { Text("Odśwież") }
        }
        Text("Skrzynka nadawcza", style = MaterialTheme.typography.titleLarge)
        Text("Lokalny rejestr operacji. Akceptacja SMTP nie oznacza doręczenia.",
            style = MaterialTheme.typography.bodySmall)
        if (recoveryNotice.isNotBlank()) Text(recoveryNotice, style = MaterialTheme.typography.bodySmall)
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
                    }
                }
            }
        }
    }
}
