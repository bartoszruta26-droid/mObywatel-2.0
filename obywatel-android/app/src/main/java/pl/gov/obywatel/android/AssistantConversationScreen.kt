// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import pl.gov.obywatel.android.ai.speech.dictation.LocalDictationPanel

/** Deterministic help is independent of model installation, document access and external tools. */
internal fun localAssistantHelp(input: String): String {
    val question = input.trim().lowercase(Locale.ROOT)
    return when {
        "autopilot" in question || "chatgpt" in question ->
            "Otwórz ChatGPT i wybierz wtyczkę AutoPilot. Bezpośredni kanał komunikacji nie jest jeszcze dostępny; nie wysłano żadnych danych."
        "pin" in question || "logow" in question || "hasło" in question ->
            "Otwórz Więcej → Ustawienia → PIN aplikacji. Ustaw 1–8 cyfr lub pozostaw puste pola, aby korzystać bez PIN-u. Zmiana aktywnej blokady wymaga dotychczasowego sekretu."
        "qr" in question || "vcard" in question ->
            "W zakładce QR możesz przygotować wizytówkę kontaktową lub kod strony internetowej oraz ofertę sesji OWD. Oferta OWD nie zawiera danych osobowych."
        "dokument" in question || "kafel" in question ->
            "Otwórz Więcej → Ustawienia → Edytuj dane dokumentów. Widoczność dokumentów ustawisz w osobnej sekcji."
        "kopi" in question || "archiw" in question ->
            "W Więcej → Ustawienia dostępny jest eksport szyfrowanego archiwum danych. Zachowaj hasło i plik w bezpiecznym miejscu."
        else -> "Mogę pomóc w obsłudze dokumentów, PIN-u, kodów QR, kopii danych i AutoPilota. Do swobodnej rozmowy potrzebny jest działający model LLM; możesz otworzyć ChatGPT."
    }
}

private data class LocalAssistantMessage(val user: Boolean, val text: String)

@Composable
internal fun AssistantConversationScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val mode = remember(context) { AssistantPreferences.mode(context) }
    val preferredModel = remember(context) { AssistantPreferences.preferredModel(context) }
    var draft by remember { mutableStateOf("") }
    var externalStatus by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf<LocalAssistantMessage>() }
    val localBridge = remember { BridgeLocalSessionModel() }
    DisposableEffect(localBridge) { onDispose { localBridge.close() } }
    val bridgeStatus = remember(localBridge) { localBridge.status(android.os.SystemClock.elapsedRealtime()) }
    var showDictation by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var inboxStatus by remember { mutableStateOf("") }

    fun submit() {
        val text = draft.trim()
        if (!mode.local || text.isBlank() || text.length > 2000) return
        messages.add(LocalAssistantMessage(true, text))
        val reply = localAssistantHelp(text)
        messages.add(LocalAssistantMessage(false, reply))
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    AppNotificationInbox.add(context, InboxCategory.CHATBOT, "Odpowiedź asystenta lokalnego", reply)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { inboxStatus = "Nie zapisano odpowiedzi w skrzynce powiadomień." }
        }
        while (messages.size > 40) { messages.removeAt(0); messages.removeAt(0) }
        draft = ""
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("‹  Powrót", color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text("Asystent AI", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Tryb: ${mode.label}", style = MaterialTheme.typography.bodySmall)
        if (inboxStatus.isNotBlank()) Text(inboxStatus, color = MaterialTheme.colorScheme.error)
        if (mode.local) {
            Text("Model LLM: brak aktywnego silnika. Dostępna pomoc lokalna.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            preferredModel?.let { Text("Preferowany model: ${it.substringAfterLast('/')}", style = MaterialTheme.typography.bodySmall) }
        }
        if (mode.autoPilot) Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AutoPilot", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Połączenie z wtyczką: niedostępne. Model lokalny: ${if (bridgeStatus.phase == BridgeLocalPhase.OPEN) "gotowy" else "zamknięty"}; transport: brak.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    externalStatus = if (runCatching { uriHandler.openUri("https://chatgpt.com/") }.isSuccess)
                        "Otwarto ChatGPT. Wybierz AutoPilot w ChatGPT." else "Nie udało się otworzyć ChatGPT."
                }, modifier = Modifier.fillMaxWidth().testTag("assistant-open-chatgpt")) { Text("Otwórz ChatGPT / AutoPilot") }
                if (externalStatus.isNotBlank()) Text(externalStatus, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (mode.local) {
            if (messages.isEmpty()) Text("W czym mogę pomóc? Wpisz pytanie dotyczące aplikacji.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            messages.forEach { message ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor =
                    if (message.user) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(if (message.user) "Ty" else "Asystent lokalny", fontWeight = FontWeight.SemiBold)
                        Text(message.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            OutlinedTextField(draft, { if (it.length <= 2000) draft = it },
                modifier = Modifier.fillMaxWidth().testTag("assistant-message"), label = { Text("Wiadomość") },
                minLines = 2, maxLines = 5)
            Button(onClick = { submit() }, enabled = draft.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Wyślij") }
            OutlinedButton(onClick = { showDictation = !showDictation }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showDictation) "Zwiń dyktowanie" else "Dyktowanie lokalne")
            }
            if (showDictation) LocalDictationPanel(onUseDraft = { text -> draft = text.take(2000); showDictation = false })
            TextButton(onClick = { messages.clear(); draft = "" }) { Text("Wyczyść rozmowę") }
        } else {
            Text("Tryb AutoPilot: otwórz ChatGPT. Bez aktywnego transportu wiadomości nie są przekazywane wtyczce.", style = MaterialTheme.typography.bodyMedium)
        }
        Text("Odpowiedzi lokalne są zapisywane w zaszyfrowanej skrzynce powiadomień. Pytania nie są zapisywane w skrzynce ani wysyłane automatycznie do ChatGPT lub AutoPilota.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
