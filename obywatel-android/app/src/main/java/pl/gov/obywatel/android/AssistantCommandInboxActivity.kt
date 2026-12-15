// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Dedicated public share target. No access to account stores or application data.
 * External text is untrusted; even a valid command requires local confirmation. */
class AssistantCommandInboxActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bytes = runCatching {
            require(intent.action == Intent.ACTION_SEND && intent.type == "text/plain")
            val text = requireNotNull(intent.getStringExtra(Intent.EXTRA_TEXT))
            require(text.length <= AssistantHandoffCodec.MAX_REPLY_BYTES)
            text.toByteArray(Charsets.UTF_8).also { require(it.size <= AssistantHandoffCodec.MAX_REPLY_BYTES) }
        }.getOrNull()
        val reply = bytes?.let { AssistantReplyInbox.session.preview(it) }
        val command = if (reply == null) bytes?.let {
            runCatching { AssistantIncomingCommandCodec.decode(it) }.getOrNull()
        } else null
        // The original external intent is not forwarded to the main activity.
        setIntent(Intent())
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    var displayed by remember { mutableStateOf(false) }
                    var status by remember { mutableStateOf("") }
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Polecenie z aplikacji zewnętrznej", style = MaterialTheme.typography.titleLarge)
                        Text("Nadawca niezweryfikowany. Samo udostępnienie nie potwierdza pochodzenia polecenia.")
                        if (reply != null && bytes != null) {
                            Text("Odpowiedź do oczekującego polecenia")
                            Text(reply.answer.orEmpty())
                            Button(enabled = !displayed, onClick = {
                                if (AssistantReplyInbox.session.accept(bytes, reply.requestId)) {
                                    displayed = true
                                    status = "Zaimportowano odpowiedź. Wróć do panelu wymiany poleceń."
                                } else status = "Przekazanie zakończone albo odpowiedź już przyjęta."
                            }) { Text("Przyjmij odpowiedź") }
                        } else if (command == null) {
                            Text("Nie rozpoznano polecenia ani odpowiedzi do aktywnego przekazania.")
                        } else {
                            when (command.action) {
                                AssistantIncomingAction.SHOW_MESSAGE -> {
                                    Text("Działanie: wyświetl komunikat")
                                    if (!displayed) {
                                        Button(onClick = { displayed = true }) { Text("Wyświetl komunikat") }
                                    } else {
                                        Text("Treść zewnętrzna (niezweryfikowana):",
                                            style = MaterialTheme.typography.labelLarge)
                                        Text(command.message.orEmpty())
                                        OutlinedButton(onClick = {
                                            val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                                                .putExtra(Intent.EXTRA_TEXT, AssistantIncomingCommandCodec.displayedResult(command))
                                            status = if (runCatching {
                                                startActivity(Intent.createChooser(share, "Przekaż wynik polecenia"))
                                            }.isSuccess) "Otwarto wybór odbiorcy. Brak potwierdzenia odbioru."
                                            else "Nie można udostępnić wyniku."
                                        }) { Text("Udostępnij wynik") }
                                    }
                                }
                                AssistantIncomingAction.OPEN_APP -> {
                                    Text("Działanie: otwórz aplikację zwykłą ścieżką uruchomienia.")
                                    Button(onClick = {
                                        val launch = packageManager.getLaunchIntentForPackage(packageName)
                                        if (launch != null && runCatching { startActivity(launch) }.isSuccess) finish()
                                        else status = "Nie można otworzyć aplikacji."
                                    }) { Text("Otwórz aplikację") }
                                }
                            }
                        }
                        if (status.isNotBlank()) Text(status)
                        TextButton(onClick = { finish() }) { Text("Zamknij") }
                    }
                }
            }
        }
    }
}
