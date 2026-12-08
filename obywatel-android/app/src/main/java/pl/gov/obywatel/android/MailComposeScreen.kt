// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal data class MailDraft(val to: String = "", val subject: String = "", val text: String = "",
    val replyToMessageId: String? = null)

@Composable
internal fun MailComposeScreen(initial: MailDraft, busy: Boolean, status: String,
    onBack: () -> Unit, onSend: (MailDraft) -> Unit) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack, enabled = !busy) { Text("‹ Powrót") }
        Text("Nowa wiadomość", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(draft.to, { draft = draft.copy(to = it.take(4096)) }, label = { Text("Do") },
            modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
        OutlinedTextField(draft.subject, { draft = draft.copy(subject = it.take(1000)) }, label = { Text("Temat") },
            modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
        OutlinedTextField(draft.text, { draft = draft.copy(text = it.take(128 * 1024)) }, label = { Text("Treść") },
            modifier = Modifier.fillMaxWidth(), minLines = 6, enabled = !busy)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
        Button(onClick = { confirm = true }, enabled = !busy && draft.to.isNotBlank(),
            modifier = Modifier.fillMaxWidth()) { Text("Wyślij") }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("Potwierdź wysłanie") }, text = { Text("Odbiorca: " + draft.to) },
        confirmButton = { TextButton(onClick = { confirm = false; onSend(draft) }) { Text("Wyślij wiadomość") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Anuluj") } })
}
