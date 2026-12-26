// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Intent
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun AssistantHandoffPanel(recipient: String? = null, initialCommand: String = "") {
    val context = LocalContext.current
    val destination = AssistantHandoffRecipient.fromLabel(recipient)
    var command by remember(initialCommand) { mutableStateOf(initialCommand) }
    var pending by remember { mutableStateOf<AssistantHandoffRequest?>(null) }
    var response by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var snapshot by remember { mutableStateOf<String?>(null) }
    val inbox by AssistantReplyInbox.session.state.collectAsState()
    val pendingId = pending?.requestId
    DisposableEffect(pendingId) {
        onDispose { pendingId?.let { AssistantReplyInbox.session.end(it) } }
    }
    LaunchedEffect(inbox, pendingId) {
        if (pendingId != null && inbox?.requestId == pendingId) {
            inbox?.answer?.let {
                answer = it
                status = "Odpowiedź skorelowana z poleceniem; nadawca niezweryfikowany."
            }
        }
    }
    LaunchedEffect(pendingId) {
        val id = pendingId ?: return@LaunchedEffect
        while (AssistantReplyInbox.session.isActive(id)) {
            delay(1000)
        }
        if (pending?.requestId == id) {
            pending = null
            response = ""
            answer = ""
            status = "Przekazanie wygasło. Przygotuj nowe polecenie."
        }
    }
    MobywatelMcpServerEntry()
    Text(recipient?.let { "Wymiana poleceń — $it" } ?: "Wymiana poleceń z ChatGPT / Julia / AutoPilot", style = MaterialTheme.typography.titleSmall)
    Text("Przekazanie ręczne. Wybierz odbiorcę w Androidzie i zatwierdź polecenie w ChatGPT. Nie wysyłaj danych pacjentów, haseł ani treści dokumentów.", style = MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = {
        snapshot = MobywatelCommunicationSnapshot.encode(AppDiagnostics.log.state.value)
    }, modifier = Modifier.fillMaxWidth()) { Text("Przygotuj raport komunikacji dla AutoPilot") }
    snapshot?.let { report ->
        Text("Podgląd raportu — tylko liczniki i kategorie błędów. Bez haseł, tokenów i danych dokumentów. Raport nie jest aktualizowany automatycznie.",
            style = MaterialTheme.typography.bodySmall)
        Text("Liczniki dotyczą zachowanego bufora. Brak zdarzeń nie potwierdza działania połączenia.", style = MaterialTheme.typography.bodySmall)
        Text(report, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
                status = if (runCatching { context.startActivity(Intent.createChooser(share, "Udostępnij raport diagnostyczny")) }.isSuccess)
                    "Otwarto wybór odbiorcy. Nie potwierdzono odbioru raportu."
                else "Nie można otworzyć udostępniania."
            }) { Text("Udostępnij raport") }
            TextButton(onClick = { snapshot = null }) { Text("Anuluj") }
        }
    }
    OutlinedTextField(command, { if (it.length <= 2000) command = it }, label = { Text(recipient?.let { "Polecenie dla $it" } ?: "Polecenie dla AutoPilota lub Julii") },
        modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4, enabled = pending == null)
    OutlinedButton(enabled = command.isNotBlank() && pending == null, onClick = {
        val request = runCatching { observeHandoffStage(DiagnosticStage.HANDOFF_PREPARE) { AssistantHandoffCodec.request(command) } }
            .getOrElse { status = "Nie udało się przygotować polecenia."; return@OutlinedButton }
        if (!AssistantReplyInbox.session.begin(request.requestId)) {
            status = "Inne przekazanie już oczekuje na odpowiedź."
            return@OutlinedButton
        }
        val message = destination.handoffText(request)
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        // Address the installed ChatGPT app when its actual share activity is available.
        // This is a user-initiated Android handoff, not automatic plugin invocation.
        val direct = if (destination.preferChatGptShare)
            Intent(share).setPackage("com.openai.chatgpt") else null
        val opened = runCatching {
            observeHandoffStage(DiagnosticStage.SHARE_CHOOSER) {
                if (direct != null && direct.resolveActivity(context.packageManager) != null) {
                    if (runCatching { context.startActivity(direct) }.isFailure)
                        context.startActivity(Intent.createChooser(share, "Przekaż polecenie do ChatGPT"))
                } else context.startActivity(Intent.createChooser(share, "Przekaż polecenie do ChatGPT"))
            }
        }.isSuccess
        if (opened) {
            pending = request; answer = ""; response = ""
            status = "Przekazanie przygotowane. " + destination.selectionHint + " Brak potwierdzenia odbioru."
        } else {
            AssistantReplyInbox.session.end(request.requestId)
            status = "Nie można otworzyć udostępniania."
        }
    }, modifier = Modifier.fillMaxWidth()) { Text("Udostępnij polecenie") }
    pending?.let { request ->
        Text("Identyfikator: ${request.requestId}", style = MaterialTheme.typography.labelSmall)
        Text("Oczekiwanie na odpowiedź: maksymalnie 60 minut w bieżącej sesji.", style = MaterialTheme.typography.bodySmall)
        Text("Udostępnij odpowiedź JSON z ChatGPT do mObywatel — polecenia asystenta lub wklej ją poniżej. Import wymaga potwierdzenia.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(response, { if (it.length <= AssistantHandoffCodec.MAX_REPLY_BYTES) response = it },
            label = { Text("Wklej odpowiedź JSON") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 5)
        OutlinedButton(enabled = response.isNotBlank(), onClick = {
            val accepted = runCatching {
                observeHandoffStage(DiagnosticStage.REPLY_VALIDATION) {
                    check(AssistantReplyInbox.session.accept(response.toByteArray(Charsets.UTF_8), request.requestId))
                }
            }.isSuccess
            if (!accepted) status = "Odrzucono odpowiedź: błędny format, identyfikator lub ponowny import."
        }) { Text("Odbierz odpowiedź") }
        TextButton(onClick = { recordHandoffEnded(replyAccepted = answer.isNotBlank()); AssistantReplyInbox.session.end(request.requestId); pending = null; response = ""; answer = ""; status = "" }) { Text("Zakończ przekazanie") }
    }
    if (answer.isNotBlank()) {
        Text("Odpowiedź zewnętrzna (niezweryfikowana)", style = MaterialTheme.typography.titleSmall)
        Text(answer)
        ReadingAction("Odpowiedź zewnętrzna", answer)
    }
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
}
