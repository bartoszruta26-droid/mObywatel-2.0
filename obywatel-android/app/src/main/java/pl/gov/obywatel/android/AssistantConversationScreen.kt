// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import pl.gov.obywatel.android.ai.speech.dictation.LocalDictationPanel
import pl.gov.obywatel.android.ai.catalog.VerifiedModelManagement
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyProfile
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyMetrics
import pl.gov.obywatel.android.ai.assistant.data.LlamaLocalReply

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
        Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().fillMaxHeight(0.9f)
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
internal fun AssistantConversationScreen(onBack: () -> Unit, settingsMode: Boolean = false, popupMode: Boolean = false,
    management: VerifiedModelManagement? = null) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val downloaded = remember(context, management) {
        if (management == null) activeQwen(context)?.let { DownloadedQwen(context.applicationContext, it) } else null
    }
    val educational = downloaded?.pack?.medical == true
    var specialty by remember(downloaded) { mutableStateOf(MedicalStudy.GENERAL) }
    val hasEngine = management != null || downloaded != null
    val mode = remember(context) { AssistantPreferences.mode(context) }
    val preferredModel = remember(context) { AssistantPreferences.preferredModel(context) }
    val scope = rememberCoroutineScope()
    var history by remember { mutableStateOf<AssistantHistory?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var managing by remember { mutableStateOf(settingsMode) }
    val work = backgroundTasks()
    var changing by remember { mutableStateOf(false) }
    var generationJob by work.generation
    val busy = changing || generationJob != null
    var generating by work.generating
    var provisionalReply by work.preview
    var status by work.assistantStatus
    var draft by remember { mutableStateOf("") }
    var editSource by remember(selectedId) { mutableStateOf<String?>(null) }
    var beforeEdit by remember(selectedId) { mutableStateOf<Pair<String, String>?>(null) }
    var draftTarget by remember { mutableStateOf<ContentDraftTarget?>(null) }
    var task by remember(selectedId) { mutableStateOf<AssistantTask?>(null) }
    var tool by remember { mutableStateOf<String?>(null) }
    var payload by remember { mutableStateOf("") }
    fun openTool(name: String, text: String = "") {
        payload = text
        tool = name
    }
    var certificateId by remember(tool) { mutableStateOf<String?>(null) }
    tool?.let { name ->
        androidx.compose.ui.window.Dialog(onDismissRequest = {
            if (certificateId != null) certificateId = null else { tool = null; payload = "" }
        },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)) {
            Surface(Modifier.fillMaxSize()) {
                if (name == "Dokumenty") AssistantDocumentPicker(payload) { tool = null; payload = "" }
                else if (name == "Poczta") MailInboxScreen(syncOnOpen = true, onBack = { tool = null })
                else if (name == "Recepta") FormBridgeHost { ForeignPrescriptionEditorScreen { tool = null } }
                else if (name == "Lekarze") MedicalDoctorDirectoryScreen { tool = null }
                else if (name == "Zaświadczenia") {
                    val id = certificateId
                    if (id == null) InternationalMedicalCertificateManagerScreen(
                        onBack = { tool = null; payload = "" },
                        onEdit = { certificateId = it },
                        initialSearch = payload
                    )
                    else key(id) { FormBridgeHost { InternationalMedicalCertificateEditorScreen(id) { certificateId = null } } }
                }
                else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { tool = null; payload = "" }) { Text("Wróć do rozmowy") }
                    if (name == "WWW") AssistantBrowser(payload)
                    else AssistantHandoffPanel(recipient = name, initialCommand = payload)
                }
            }
        }
    }
    val requestedProfile = remember(context) { AssistantPreferences.replyProfile(context) }
    val profile = if (downloaded?.pack?.onnx == true && requestedProfile.contextTokens > 2048)
        LocalReplyProfile.EXTENDED else requestedProfile
    var sources by remember(selectedId) { mutableStateOf("") }
    if (sources.isNotEmpty()) AlertDialog(onDismissRequest = { sources = "" },
        title = { Text("Fragmenty przekazane modelowi") },
        text = { Text(sources, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = { sources = "" }) { Text("Zamknij") } })
    var pass by work.pass
    var targetMenu by remember { mutableStateOf(false) }
    var externalStatus by remember { mutableStateOf("") }
    var showDictation by remember { mutableStateOf(false) }
    var includeLocalContext by remember(selectedId) { mutableStateOf(false) }
    val localBridge = remember { BridgeLocalSessionModel() }
    DisposableEffect(localBridge) { onDispose { localBridge.close() } }
    val bridgeStatus = remember(localBridge) { localBridge.status(android.os.SystemClock.elapsedRealtime()) }

    fun openChat(id: String?) {
        selectedId = id
        draft = ""
        draftTarget = null
        showDictation = false
        managing = false
    }

    fun change(transform: (AssistantHistory) -> AssistantHistory, after: (AssistantHistory) -> Unit = {}) {
        if (busy || history == null) return
        changing = true
        status = ""
        scope.launch {
            try {
                val next = withContext(Dispatchers.IO) { AssistantHistoryStore.update(context, transform) }
                history = next
                after(next)
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { status = "Nie zapisano zmiany. Sprawdź limit historii lub hierarchię projektów." }
            finally { changing = false }
        }
    }

    val initialRevision = remember { work.historyRevision }
    LaunchedEffect(work.historyRevision) {
        try {
            val saved = withContext(Dispatchers.IO) { AssistantHistoryStore.load(context) }
            history = saved
            selectedId = if (work.historyRevision != initialRevision) work.completedChat ?: saved.openingChat() else saved.openingChat()
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Nie można odczytać zaszyfrowanej historii. Nie zastąpiono jej pustymi danymi." }
    }

    fun newChat(project: String? = null) {
        val id = AssistantHistoryStore.newId()
        change({ it.addChat(id, project, System.currentTimeMillis()) }) { openChat(id) }
    }
    if (!busy && mode.local && hasEngine) editSource?.let { source ->
        PolishEditor(source, downloaded, management, dismiss = { editSource = null }) { replacement ->
            beforeEdit = draft to replacement
            draft = replacement
            editSource = null
            showDictation = false
        }
    }

    val navigationAvailable = LocalTileAction.current != null
    fun submit() {
        val question = draft.trim()
        if (!mode.local || question.isBlank() || question.length > profile.questionChars || busy || history == null) return
        documentQuery(question)?.let { query ->
            if (navigationAvailable) { draft = ""; openTool("Dokumenty", query) }
            else status = "Otwórz asystenta z ekranu głównego."
            return
        }
        val target = draftTarget
        if (target != null && !hasEngine) return
        val writing = task
        if (isDocumentCommand(question) && (writing != null || target != null)) {
            status = "Przełącz na tryb Rozmowa, aby otworzyć formularz."
            return
        }
        if (writing == AssistantTask.COMMAND) {
            openTool("Android", draft)
            return
        }
        if (target == null && writing == null) {
            assistantRoute(question)?.let { (name, value) ->
                if (name in setOf("Recepta", "Lekarze", "Zaświadczenia")) draft = ""
                openTool(name, value)
                return
            }
        }
        if (isDocumentCommand(question)) {
            status = "Wybierz tryb Rozmowa. Użyj /recepta lub /lekarze bez danych albo /zaswiadczenia z numerem lub nazwiskiem."
            return
        }
        val modelPrompt = if (educational && writing == null && target == null) specialty.prompt(question)
            else if (writing != null) writing.prompt(question) else target?.let { ContentDraftRequest(it, question).prompt() } ?: question
        if (modelPrompt == null || modelPrompt.length > profile.questionChars) {
            status = "Skróć temat. Łącznie z poleceniem może mieć do ${profile.questionChars} znaków."
            return
        }
        val existingId = selectedId
        val id = existingId ?: AssistantHistoryStore.newId()
        val localContext = if (writing == null && includeLocalContext && hasEngine && existingId != null) {
            LlamaLocalReply.boundedStoredHistory(
                history?.chats?.singleOrNull { it.id == existingId }?.messages.orEmpty(), profile)
        } else emptyList()
        status = ""
        provisionalReply = ""
        generationJob = work.scope.launch(start = CoroutineStart.LAZY) {
            try {
                generating = hasEngine
                var completedMetrics: LocalReplyMetrics? = null
                val plan = if (hasEngine && writing == null && target == null) withContext(Dispatchers.IO) {
                    val enabled = context.getSharedPreferences("local_qwen_v1", android.content.Context.MODE_PRIVATE)
                        .getBoolean(LEGAL_CONTEXT_ENABLED, true)
                    LegalContext.optionalPlan(enabled, profile, localContext, modelPrompt, question) {
                        legalInformationEntries.map { it.title to legalSourceText(context, it) }
                    }
                } else LegalContext.Plan(if (target == null) localContext else emptyList(), "")
                val legal = plan.sources
                suspend fun infer(raw: String): String? {
                    val input = if (writing == null && target == null) markdownPrompt(raw,
                        if (downloaded?.pack?.onnx == false) 120_000 else profile.questionChars) else raw
                    return withContext(Dispatchers.Default) { (if (downloaded != null) downloaded.reply(input, plan.history,
                        { if (writing == null) provisionalReply = it }, { completedMetrics = it })
                    else requireNotNull(management).generateLocalReply(input, plan.history, onPreview = { text ->
                        if (writing == null) provisionalReply = text
                    }, onMetrics = { completedMetrics = it },
                        preferredThreads = AssistantPreferences.effectiveInferenceThreads(context),
                        profile = profile)) }
                }
                var generated = if (!hasEngine) localAssistantHelp(question) else infer(legal + modelPrompt) ?: run {
                    status = downloaded?.lastFailure ?: "Nie uzyskano odpowiedzi. Sprawdź model lub wybierz mniejszy profil."
                    return@launch
                }
                if (hasEngine && writing == null && target == null) {
                    val passes = AssistantPreferences.reviewPasses(context)
                    for (round in 2..passes) {
                        val input = "Sprawdź poprawność odpowiedzi na pytanie. Zwróć tylko poprawioną odpowiedź.\nPytanie: $question\nSzkic: $generated"
                        if ((legal.isNotEmpty() && legal.toByteArray().size > LegalContext.budget(profile, plan.history, input)) ||
                            input.length > profile.questionChars || completedMetrics?.endedByLimit == true) {
                            status = "Zakończono przed kolejną korektą z powodu limitu profilu."
                            break
                        }
                        pass = round
                        val previous = completedMetrics
                        val revised = infer(legal + input)
                        if (revised.isNullOrBlank() || completedMetrics?.endedByLimit == true) {
                            completedMetrics = previous
                            status = "Zachowano ostatnią pełną odpowiedź."
                            break
                        }
                        if (generated == revised) break
                        generated = revised
                    }
                }
                val reply = checkedAssistantDraft(writing, question, generated)
                generating = false
                provisionalReply = ""
                val next = withContext(Dispatchers.IO) {
                    AssistantHistoryStore.update(context) { saved ->
                        val withChat = if (existingId == null) saved.addChat(id, null, System.currentTimeMillis()) else saved
                        withChat.appendTurn(id, question, reply, System.currentTimeMillis(),
                            endedByLimit = completedMetrics?.endedByLimit == true, legalSources = legal)
                    }
                }
                history = next
                work.completedChat = id
                work.historyRevision++
                openChat(id)
                if (plan.insufficient) status = "Znaleziono materiały prawne, ale zabrakło miejsca. Odpowiedź powstała bez nich. Skróć pytanie lub zwiększ kontekst."
                try {
                    withContext(Dispatchers.IO) {
                        AppNotificationInbox.add(context, InboxCategory.CHATBOT, "Odpowiedź asystenta lokalnego", "Otwórz historię rozmów asystenta.")
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { status = "Rozmowa zapisana, lecz nie dodano powiadomienia." }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                status = "Generowanie anulowane. Wiadomość pozostaje w polu edycji."
                throw cancelled
            }
            catch (_: Exception) { status = "Nie uzyskano lub nie zapisano odpowiedzi lokalnej." }
            finally { pass = 0; provisionalReply = ""; generating = false; generationJob = null }
        }
        generationJob?.start()
    }

    androidx.activity.compose.BackHandler(enabled = generating || (settingsMode && !managing)) {
        if (generating) onBack() else if (!changing) managing = true
    }
    val saved = history
    val chat = saved?.chats?.firstOrNull { it.id == selectedId }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (popupMode) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Asystent AI", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(enabled = !changing, onClick = onBack, modifier = Modifier.testTag("assistant-close")) {
                    Icon(Icons.Filled.Close, contentDescription = "Zamknij rozmowę")
                }
            }
        } else Text("‹  Powrót", color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("assistant-close").clickable(enabled = !changing) { if (!generating && settingsMode && !managing) managing = true else onBack() }.padding(vertical = 8.dp))
        if (!popupMode) Text(if (managing) "Historia rozmów i projekty" else "Asystent AI",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.error)
        if (educational) Text("Tryb edukacyjny • tylko tekst. Nie podawaj danych identyfikujących. Wyniki wymagają weryfikacji. Bez diagnozy i analizy obrazów.", style = MaterialTheme.typography.bodySmall)
        if (pass > 1) Text("Korekta • przebieg $pass")
        if (generating) Text("Możesz zamknąć okno. Odpowiedź zapisze się w historii rozmowy.")
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (saved == null) {
            if (status.isBlank()) Text("Odczytywanie historii…")
            return@Column
        }
        if (managing) {
            AssistantHistoryPanel(saved, busy,
                onNewChat = { newChat(it) },
                onOpen = { id -> change({ h -> h.copy(lastId = id) }) { openChat(id) } },
                onChange = { transform -> change(transform) { next ->
                    if (next.chats.none { it.id == selectedId }) {
                        selectedId = next.openingChat(); draft = ""; showDictation = false
                    }
                } })
            return@Column
        }
        if (settingsMode) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { managing = true }, enabled = !busy, modifier = Modifier.weight(1f).testTag("assistant-history")) { Text("Historia / projekty") }
            OutlinedButton(onClick = { newChat(chat?.projectId) }, enabled = !busy, modifier = Modifier.weight(1f).testTag("assistant-new-chat")) { Text("Nowa rozmowa") }
        }
        if (settingsMode && chat != null) {
            Text(chat.title, style = MaterialTheme.typography.titleLarge)
            if (settingsMode) Text(saved.projectPath(chat.projectId), style = MaterialTheme.typography.bodySmall)
            if (settingsMode) TextButton(enabled = !busy, onClick = {
                change({ it.selectDefault(if (saved.defaultId == chat.id) null else chat.id) })
            }) { Text(if (saved.defaultId == chat.id) "★ Rozmowa domyślna — odznacz" else "☆ Ustaw jako rozmowę domyślną") }
        }
        if (settingsMode) Text("Tryb: ${mode.label}", style = MaterialTheme.typography.bodySmall)
        if (settingsMode && mode.local) {
            Text(if (downloaded != null) "Model lokalny: ${downloaded.pack.title}" else if (!hasEngine) "Model LLM: brak skonfigurowanego zaufanego katalogu. Dostępna pomoc lokalna."
                else "Model LLM: lokalna odpowiedź z aktywnego zweryfikowanego modelu. Gotowość potwierdza dopiero generowanie.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (settingsMode) preferredModel?.let { Text("Preferowany model: ${it.substringAfterLast('/')}", style = MaterialTheme.typography.bodySmall) }
        }
        if (settingsMode && mode.autoPilot) CollapsibleGraphicSettingsSection("Połączenie AutoPilot") { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AutoPilot", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Połączenie z wtyczką: niedostępne. Model lokalny: ${if (bridgeStatus.phase == BridgeLocalPhase.OPEN) "gotowy" else "zamknięty"}; transport: brak.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    externalStatus = if (runCatching { observeHandoffStage(DiagnosticStage.WEB_LINK_DISPATCH) { uriHandler.openUri("https://chatgpt.com/") } }.isSuccess)
                        "Przekazano adres ChatGPT do Androida. Wybierz AutoPilot; sesja nie została potwierdzona." else "Nie udało się otworzyć ChatGPT."
                }, modifier = Modifier.fillMaxWidth().testTag("assistant-open-chatgpt")) { Text("Otwórz ChatGPT / AutoPilot") }
                if (externalStatus.isNotBlank()) Text(externalStatus, style = MaterialTheme.typography.bodySmall)
                CollapsibleGraphicSettingsSection("Przekazanie do AutoPilot") { AssistantHandoffPanel() }
            }
        } }
        if (chat?.messages.isNullOrEmpty() && mode.local) Text("W czym mogę pomóc? Wpisz pytanie dotyczące aplikacji.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        val messages = chat?.messages.orEmpty()
        val inputFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        messages.indices.toList().takeLast(if (settingsMode) messages.size else 12).forEach { i ->
            val message = messages[i]
            val prompt = if (message.user) message.text else messages.getOrNull(i - 1)?.takeIf { it.user }?.text
            key(selectedId, i, message.text) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.user) Arrangement.End else Arrangement.Start) {
                Surface(
                    modifier = Modifier.fillMaxWidth(0.88f),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = 16.dp, topEnd = 16.dp,
                        bottomStart = if (message.user) 16.dp else 4.dp,
                        bottomEnd = if (message.user) 4.dp else 16.dp
                    ),
                    color = if (message.user) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (message.user) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Column(Modifier.padding(12.dp)) {
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            if (message.user) Text(message.text, style = MaterialTheme.typography.bodyLarge)
                            else AssistantMarkdown(message.text)
                        }
                        var read by remember { mutableStateOf(false) }
                        var more by remember { mutableStateOf(false) }
                        val canUse = !busy && mode.local && draft.isBlank()
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            ChatAction(Icons.Filled.VolumeUp, "Odczytaj") { read = true }
                            ChatAction(Icons.Filled.ContentCopy, "Kopiuj") {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(message.text))
                            }
                            if (message.user) {
                                ChatAction(Icons.Filled.Edit, "Edytuj pytanie", canUse && message.text.length <= profile.questionChars) {
                                    task = null
                                    draftTarget = null
                                    draft = message.text
                                    inputFocus.requestFocus()
                                }
                            } else if (prompt != null && hasEngine) {
                                ChatAction(Icons.Filled.Refresh, "Wygeneruj ponownie", canUse && prompt.length <= profile.questionChars && !prompt.startsWith("/")) {
                                    task = null
                                    draftTarget = null
                                    draft = prompt
                                    submit()
                                }
                            }
                            if (hasEngine) ChatAction(Icons.Filled.AutoFixHigh, "Redaguj", canUse) {
                                task = null
                                draftTarget = null
                                editSource = message.text
                            }
                            Box {
                                ChatAction(Icons.Filled.MoreHoriz, "Opcje") { more = true }
                                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                                    if (message.legalSources.isNotBlank()) DropdownMenuItem(
                                        text = { Text("Materiały prawne") },
                                        onClick = { more = false; sources = message.legalSources })
                                    DropdownMenuItem(text = { Text("Edytuj jako nową wiadomość") },
                                        enabled = canUse && message.text.length <= profile.questionChars, onClick = {
                                            more = false
                                            draft = message.text
                                            task = null
                                            draftTarget = null
                                            inputFocus.requestFocus()
                                        })
                                    if (navigationAvailable && !message.endedByLimit && message.text.length in 1..32000)
                                        DropdownMenuItem(text = { Text("Wstaw do formularza…") }, enabled = !busy,
                                            onClick = { more = false; openTool("Dokumenty", "\n" + message.text) })
                                    if (!message.endedByLimit && message.text.length <= 2000)
                                        DropdownMenuItem(text = { Text("Przekaż do ChatGPT") }, enabled = !busy,
                                            onClick = { more = false; openTool("ChatGPT", message.text) })
                                }
                            }
                        }
                        if (read) ReadingPreview("Wiadomość", message.text, message.endedByLimit) { read = false }
                        if (message.endedByLimit) {
                            Text("Osiągnięto limit generowania. Odpowiedź może być niepełna.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("assistant-local-reply-limit"))
                        }
                    }
                }
            }
        }
        }
        if (generating && provisionalReply.isNotEmpty()) {
            Surface(modifier = Modifier.fillMaxWidth().testTag("assistant-provisional-reply"),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.padding(12.dp)) {
                    Text("Odpowiedź w trakcie generowania", style = MaterialTheme.typography.labelMedium)
                    AssistantMarkdown(provisionalReply)
                }
            }
        }
        if (mode.local) {
            if (hasEngine) {
                Box {
                    ChatAction(Icons.Filled.Tune, "Tryb rozmowy", !busy) { targetMenu = true }
                    if (task != null || draftTarget != null) Text(task?.title ?: draftTargetLabel(draftTarget), Modifier.padding(start = 52.dp))
                    DropdownMenu(expanded = targetMenu, onDismissRequest = { targetMenu = false }) {
                        if (educational) MedicalStudy.entries.forEach { topic ->
                            DropdownMenuItem(text = { Text(topic.title) }, onClick = {
                                specialty = topic
                                task = null
                                draftTarget = null
                                targetMenu = false
                            })
                        }
                        if (!settingsMode) DropdownMenuItem(
                            text = { Text("Historia rozmowy • " + if (includeLocalContext) "włączona" else "wyłączona") },
                            onClick = { includeLocalContext = !includeLocalContext; targetMenu = false })
                        listOf(AssistantTask.LETTER, AssistantTask.POST, AssistantTask.COMMAND).forEach { choice ->
                            DropdownMenuItem(text = { Text(choice.title) }, onClick = {
                                draftTarget = null
                                task = choice
                                targetMenu = false
                            })
                        }
                        (listOf<ContentDraftTarget?>(null) + ContentDraftTarget.entries).forEach { target ->
                            DropdownMenuItem(text = { Text(draftTargetLabel(target)) }, onClick = {
                                task = null
                                draftTarget = target
                                targetMenu = false
                            })
                        }
                    }
                }
                if (task == AssistantTask.COMMAND) Text("Przejrzyj własne polecenie przed przekazaniem. Model nie zmieni treści.")
                else if (task != null || draftTarget != null) Text("Powstanie lokalny szkic zapisany w historii. Bez publikacji i bez kontekstu poprzednich wiadomości.")
            }
            if (settingsMode) CollapsibleGraphicSettingsSection("Narzędzia asystenta") {
                if (navigationAvailable) {
                    OutlinedButton(enabled = !busy, onClick = { openTool("Dokumenty") }) { Text("Wszystkie dokumenty i kafelki") }
                    Text("Wpisz /funkcje Nextcloud lub /formularz i nazwę dokumentu. W kolejnych wierszach podaj dane, np. Sklep / marka: Sklep A.")
                }
                Text("Dokumenty medyczne", fontWeight = FontWeight.SemiBold)
                Text("/recepta otwiera formularz, /lekarze katalog, a /zaswiadczenia z numerem lub nazwiskiem wyszukuje dokument lokalnie.")
                OutlinedButton(enabled = !busy, onClick = { openTool("Recepta") }) { Text("Recepta zagraniczna") }
                OutlinedButton(enabled = !busy, onClick = { openTool("Zaświadczenia") }) { Text("Zaświadczenia medyczne") }
                OutlinedButton(enabled = !busy, onClick = { openTool("Lekarze") }) { Text("Katalog lekarzy") }
                Text("W rozmowie wpisz /poczta, /www hasło, /chatgpt polecenie lub /android polecenie. Przekazanie wymaga zatwierdzenia.")
                OutlinedButton(enabled = !busy, onClick = { openTool("Poczta") }) { Text("Odbierz pocztę") }
                OutlinedButton(enabled = !busy, onClick = { openTool("WWW") }) { Text("Przeglądarka usług WWW") }
                for (destination in listOf("ChatGPT", "Android", "GitHub AutoPilot")) {
                    TextButton(enabled = !busy, onClick = { openTool(destination, draft) }) {
                        Text("Przejrzyj polecenie — " + destination)
                    }
                }
            }
            OutlinedTextField(draft, { if (it.length <= profile.questionChars) draft = it },
                modifier = Modifier.fillMaxWidth().focusRequester(inputFocus).testTag("assistant-message"), label = { Text(if (educational && draftTarget == null && task == null) specialty.title else if (draftTarget == null && task == null) "Wiadomość" else "Temat szkicu") },
                enabled = !busy, minLines = 2, maxLines = 5)
            if (hasEngine && draftTarget == null && task == null) {
                if (draft.isNotBlank()) {
                    ChatAction(Icons.Filled.AutoFixHigh, "Redaguj szkic", !busy) { editSource = draft }
                    beforeEdit?.takeIf { it.second == draft }?.let { previous ->
                        ChatAction(Icons.Filled.Undo, "Cofnij redakcję", !busy) { draft = previous.first; beforeEdit = null }
                    }
                }
                if (settingsMode) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = includeLocalContext, onCheckedChange = { includeLocalContext = it },
                        enabled = !busy && selectedId != null, modifier = Modifier.testTag("assistant-local-context"))
                    Text("Historia • do ${profile.historyTurns} tur i ${profile.historyChars} znaków")
                }
            }
            Button(onClick = { submit() }, enabled = !busy && draft.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (task == AssistantTask.COMMAND) "Przejrzyj polecenie" else if (draftTarget == null && task == null) "Wyślij" else "Generuj szkic") }
            if (generating) OutlinedButton(onClick = { generationJob?.cancel() },
                modifier = Modifier.fillMaxWidth().testTag("assistant-stop-generation")) { Text("Zatrzymaj generowanie") }
            if (settingsMode) OutlinedButton(onClick = { showDictation = !showDictation }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (showDictation) "Zwiń dyktowanie" else "Dyktowanie lokalne")
            }
            if (showDictation && !busy) LocalDictationPanel(onUseDraft = { text -> draft = text.take(2000); showDictation = false })
        } else {
            Text("AutoPilot nie jest połączony. Zarządzaj połączeniem w ustawieniach AI.", style = MaterialTheme.typography.bodyMedium)
        }
        if (settingsMode) Text("Historia jest szyfrowana i przechowywana lokalnie. Wiadomości nie są automatycznie przekazywane do ChatGPT ani AutoPilota.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun draftTargetLabel(target: ContentDraftTarget?): String = when (target) {
    null -> "Rozmowa"
    ContentDraftTarget.EMAIL -> "Poczta"
    ContentDraftTarget.JOOMLA -> "Artykuł Joomla"
    ContentDraftTarget.MOODLE -> "Kurs Moodle"
    ContentDraftTarget.NEXTCLOUD -> "Dokument Nextcloud"
}

@Composable
private fun ChatAction(icon: ImageVector, label: String, enabled: Boolean = true, action: () -> Unit) {
    IconButton(onClick = action, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(19.dp))
    }
}

internal enum class MedicalStudy(val title: String, val focus: String) {
    GENERAL("Medycyna • nauka", "wyjaśnij pojęcia i ułóż pytania kontrolne"),
    PHYSIO("Fizjoterapia", "uporządkuj informacje o funkcji, ruchu i ograniczeniach aktywności"),
    INTERNAL("Interna", "uporządkuj wywiad według układów i osi czasu"),
    CARDIO("Kardiologia", "oddziel objawy, pomiary, jednostki i okoliczności wystąpienia"),
    ORTHO("Ortopedia", "zestaw mechanizm urazu, lokalizację, stronę i zakres ruchu"),
    PEDIATRICS("Pediatria", "zestaw wiek, rozwój i obserwacje opiekuna"),
    IMAGING("Opis RTG / TK / MRI", "objaśnij terminy z gotowego opisu radiologa. Nie oceniaj obrazów"),
    RHEUM("Reumatologia", "uporządkuj lokalizację, czas sztywności i zgłoszone objawy"),
    LUNGS("Pulmonologia", "uporządkuj opis oddychania, wysiłku i pomiarów");

    fun prompt(text: String) = "Ćwiczenie edukacyjne. $title — $focus. Korzystaj tylko z materiału. " +
        "Zachowaj liczby, jednostki i negacje. Zaznacz braki. Bez diagnozy, leczenia i dawek. Odpowiedz po polsku.\n\n$text"
}
