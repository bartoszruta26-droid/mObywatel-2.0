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
            "Otwórz Więcej → Ustawienia → Bezpieczeństwo. Ustaw 1–8 cyfr lub pozostaw puste pola, aby korzystać bez PIN-u. Zmiana aktywnej blokady wymaga dotychczasowego sekretu."
        "qr" in question || "vcard" in question ->
            "W zakładce QR możesz przygotować wizytówkę kontaktową lub kod strony internetowej oraz ofertę sesji OWD. Oferta OWD nie zawiera danych osobowych."
        "dokument" in question || "kafel" in question ->
            "Otwórz Więcej → Ustawienia → Edytuj dane dokumentów. Widoczność dokumentów ustawisz w osobnej sekcji."
        "kopi" in question || "archiw" in question ->
            "W Więcej → Ustawienia dostępny jest eksport szyfrowanego archiwum danych. Zachowaj hasło i plik w bezpiecznym miejscu."
        else -> "Mogę pomóc w obsłudze dokumentów, PIN-u, kodów QR, kopii danych i AutoPilota. Do swobodnej rozmowy potrzebny jest działający model LLM; możesz otworzyć ChatGPT."
    }
}

/** Floating conversation surface: the underlying dashboard remains in composition. */
@Composable
internal fun AssistantConversationPopup(onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn
        )
    ) {
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().fillMaxHeight(0.78f)
                    .testTag("assistant-conversation-popup"),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp
            ) {
                AssistantConversationScreen(onBack = onDismiss, popupMode = true)
            }
        }
    }
}

@Composable
internal fun AssistantConversationScreen(onBack: () -> Unit, settingsMode: Boolean = false, popupMode: Boolean = false) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val mode = remember(context) { AssistantPreferences.mode(context) }
    val preferredModel = remember(context) { AssistantPreferences.preferredModel(context) }
    val scope = rememberCoroutineScope()
    var history by remember { mutableStateOf<AssistantHistory?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var managing by remember { mutableStateOf(settingsMode) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var externalStatus by remember { mutableStateOf("") }
    var showDictation by remember { mutableStateOf(false) }
    var visibleMessageCount by remember { mutableStateOf(if (settingsMode) Int.MAX_VALUE else 12) }
    var matchedMessageIndex by remember { mutableStateOf<Int?>(null) }
    val conversationScroll = rememberScrollState()
    val historyScroll = rememberScrollState()
    val localBridge = remember { BridgeLocalSessionModel() }
    DisposableEffect(localBridge) { onDispose { localBridge.close() } }
    val bridgeStatus = remember(localBridge) { localBridge.status(android.os.SystemClock.elapsedRealtime()) }

    fun openChat(id: String?, revealMessageIndex: Int? = null, clearDraft: Boolean = true) {
        val messages = history?.chats?.firstOrNull { it.id == id }?.messages.orEmpty()
        val match = revealMessageIndex?.takeIf { it in messages.indices }
        val changedChat = selectedId != id
        selectedId = id
        if (clearDraft) draft = ""
        showDictation = false
        managing = false
        matchedMessageIndex = match
        visibleMessageCount = if (match != null) {
            // Keep the preceding message as context and reveal an older match.
            maxOf(12, messages.size - maxOf(0, match - 1))
        } else if (settingsMode) Int.MAX_VALUE else 12
        if (changedChat || match != null) scope.launch { conversationScroll.scrollTo(0) }
    }

    fun change(transform: (AssistantHistory) -> AssistantHistory, after: (AssistantHistory) -> Unit = {}) {
        if (busy || history == null) return
        busy = true
        status = ""
        scope.launch {
            try {
                val next = withContext(Dispatchers.IO) { AssistantHistoryStore.update(context, transform) }
                history = next
                after(next)
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { status = "Nie zapisano zmiany. Rozmowa mogła zostać usunięta; sprawdź też limit historii lub hierarchię projektów." }
            finally { busy = false }
        }
    }

    LaunchedEffect(Unit) {
        try {
            val saved = withContext(Dispatchers.IO) { AssistantHistoryStore.load(context) }
            history = saved
            selectedId = saved.openingChat()
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Nie można odczytać zaszyfrowanej historii. Nie zastąpiono jej pustymi danymi." }
    }

    fun newChat(project: String? = null) {
        val id = AssistantHistoryStore.newId()
        change({ it.addChat(id, project, System.currentTimeMillis()) }) { openChat(id) }
    }
    fun submit() {
        val question = draft.trim()
        if (!mode.local || question.isBlank() || question.length > 2000 || busy) return
        val existingId = selectedId
        val id = existingId ?: AssistantHistoryStore.newId()
        val reply = localAssistantHelp(question)
        change({ saved ->
            val withChat = if (existingId == null) saved.addChat(id, null, System.currentTimeMillis()) else saved
            withChat.appendTurn(id, question, reply, System.currentTimeMillis())
        }) {
            openChat(id)
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        // Do not keep a second copy of the message after chat deletion.
                        AppNotificationInbox.add(context, InboxCategory.CHATBOT, "Odpowiedź asystenta lokalnego", "Otwórz historię rozmów asystenta.")
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { status = "Rozmowa zapisana, lecz nie dodano powiadomienia." }
            }
        }
    }

    val returnToEntry = managing != settingsMode
    androidx.activity.compose.BackHandler(enabled = busy || returnToEntry) {
        if (!busy) managing = settingsMode
    }
    val saved = history
    val chat = saved?.chats?.firstOrNull { it.id == selectedId }

    Column(Modifier.fillMaxSize().verticalScroll(if (managing) historyScroll else conversationScroll).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!popupMode || returnToEntry) {
                Text(if (returnToEntry && managing) "‹  Powrót do rozmowy"
                    else if (returnToEntry) "‹  Historia rozmów" else "‹  Powrót",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).testTag(if (popupMode) "assistant-back" else "assistant-close")
                        .clickable(enabled = !busy) { if (returnToEntry) managing = settingsMode else onBack() }
                        .padding(vertical = 8.dp))
            }
            if (popupMode) Text("Zamknij rozmowę ×", color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("assistant-close").clickable(enabled = !busy, onClick = onBack)
                    .padding(vertical = 8.dp))
        }
        Text(if (managing) "Historia rozmów i projekty" else "Asystent AI",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.error)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (saved == null) {
            if (status.isBlank()) Text("Odczytywanie historii…")
            return@Column
        }
        if (managing) {
            AssistantHistoryPanel(saved, busy,
                onNewChat = { newChat(it) },
                onOpen = { match ->
                    val id = match.chat.id
                    change({ h -> h.selectChat(id) }) { next ->
                        val currentMessages = next.chats.first { it.id == id }.messages
                        val currentMatch = match.messageIndex?.takeIf { index ->
                            currentMessages.getOrNull(index) == match.chat.messages.getOrNull(index)
                        }
                        openChat(id, currentMatch, clearDraft = selectedId != id)
                    }
                },
                onChange = { transform -> change(transform) { next ->
                    if (next.chats.none { it.id == selectedId }) {
                        selectedId = next.openingChat(); draft = ""; showDictation = false
                        matchedMessageIndex = null
                        visibleMessageCount = if (settingsMode) Int.MAX_VALUE else 12
                    }
                } })
            return@Column
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showDictation = false; managing = true }, enabled = !busy, modifier = Modifier.weight(1f).testTag("assistant-history")) { Text("Historia / projekty") }
            OutlinedButton(onClick = { newChat(chat?.projectId) }, enabled = !busy, modifier = Modifier.weight(1f).testTag("assistant-new-chat")) { Text("Nowa rozmowa") }
        }
        if (chat != null) {
            Text(chat.title, style = MaterialTheme.typography.titleLarge)
            if (settingsMode) Text(saved.projectPath(chat.projectId), style = MaterialTheme.typography.bodySmall)
            if (settingsMode) TextButton(enabled = !busy, onClick = {
                change({ it.selectDefault(if (saved.defaultId == chat.id) null else chat.id) })
            }) { Text(if (saved.defaultId == chat.id) "★ Rozmowa domyślna — odznacz" else "☆ Ustaw jako rozmowę domyślną") }
        }
        if (settingsMode) Text("Tryb: ${mode.label}", style = MaterialTheme.typography.bodySmall)
        if (mode.local) {
            Text("Model LLM: brak aktywnego silnika. Dostępna pomoc lokalna.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (settingsMode) preferredModel?.let { Text("Preferowany model: ${it.substringAfterLast('/')}", style = MaterialTheme.typography.bodySmall) }
        }
        if (settingsMode && mode.autoPilot) CollapsibleGraphicSettingsSection("Połączenie AutoPilot") { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AutoPilot", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Połączenie z wtyczką: niedostępne. Model lokalny: ${if (bridgeStatus.phase == BridgeLocalPhase.OPEN) "gotowy" else "zamknięty"}; transport: brak.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    externalStatus = if (runCatching { uriHandler.openUri("https://chatgpt.com/") }.isSuccess)
                        "Otwarto ChatGPT. Wybierz AutoPilot w ChatGPT." else "Nie udało się otworzyć ChatGPT."
                }, modifier = Modifier.fillMaxWidth().testTag("assistant-open-chatgpt")) { Text("Otwórz ChatGPT / AutoPilot") }
                if (externalStatus.isNotBlank()) Text(externalStatus, style = MaterialTheme.typography.bodySmall)
                CollapsibleGraphicSettingsSection("Przekazanie do AutoPilot") { AssistantHandoffPanel() }
            }
        } }
        if (chat?.messages.isNullOrEmpty() && mode.local) Text("W czym mogę pomóc? Wpisz pytanie dotyczące aplikacji.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        val messages = chat?.messages.orEmpty()
        val shownMessages = messages.takeLast(visibleMessageCount)
        val hiddenMessages = messages.size - shownMessages.size
        if (hiddenMessages > 0) {
            OutlinedButton(onClick = { visibleMessageCount = (visibleMessageCount + 12).coerceAtMost(messages.size) },
                enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("assistant-earlier-messages")) {
                Text("Pokaż wcześniejsze wiadomości ($hiddenMessages)")
            }
        }
        shownMessages.forEachIndexed { index, message ->
            val searchMatch = hiddenMessages + index == matchedMessageIndex
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.user) Arrangement.End else Arrangement.Start) {
                Surface(
                    modifier = Modifier.fillMaxWidth(0.88f),
                    border = if (searchMatch) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = 16.dp, topEnd = 16.dp,
                        bottomStart = if (message.user) 16.dp else 4.dp,
                        bottomEnd = if (message.user) 4.dp else 16.dp
                    ),
                    color = if (message.user) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (message.user) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Column(Modifier.padding(12.dp)) {
                        if (searchMatch) Text("Wynik wyszukiwania", style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.testTag("assistant-message-match"))
                        Text(if (message.user) "Ty" else "Asystent lokalny", fontWeight = FontWeight.SemiBold)
                        Text(message.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (mode.local) {
            OutlinedTextField(draft, { if (it.length <= 2000) draft = it },
                modifier = Modifier.fillMaxWidth().testTag("assistant-message"), label = { Text("Wiadomość") },
                enabled = !busy, minLines = 2, maxLines = 5)
            Button(onClick = { submit() }, enabled = !busy && draft.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Wyślij") }
            if (settingsMode) OutlinedButton(onClick = { showDictation = !showDictation }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (showDictation) "Zwiń dyktowanie" else "Dyktowanie lokalne")
            }
            if (showDictation && !busy) LocalDictationPanel(onUseDraft = { text -> draft = text.take(2000); showDictation = false })
        } else {
            Text("AutoPilot nie jest połączony. Zarządzaj połączeniem w ustawieniach AI.", style = MaterialTheme.typography.bodyMedium)
        }
        Text("Historia jest szyfrowana i przechowywana lokalnie. Wiadomości nie są automatycznie przekazywane do ChatGPT ani AutoPilota.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
