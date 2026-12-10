// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AssistantHistoryPanel(
    history: AssistantHistory, busy: Boolean,
    onNewChat: (String?) -> Unit, onOpen: (AssistantConversationMatch) -> Unit,
    onChange: ((AssistantHistory) -> AssistantHistory) -> Unit
) {
    var projectId by remember { mutableStateOf<String?>(null) }
    var allProjects by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var newProject by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var parent by remember { mutableStateOf<String?>(null) }
    var editChat by remember { mutableStateOf<String?>(null) }
    var deleteChat by remember { mutableStateOf<String?>(null) }
    var deleteProject by remember { mutableStateOf<String?>(null) }
    var clearAll by remember { mutableStateOf(false) }
    val currentProject = history.projects.firstOrNull { it.id == projectId }
    var matches by remember(history, search, currentProject?.id, allProjects) {
        mutableStateOf<List<AssistantConversationMatch>?>(null)
    }
    var searchFailed by remember(history, search, currentProject?.id, allProjects) { mutableStateOf(false) }

    LaunchedEffect(history, search, currentProject?.id, allProjects) {
        matches = null
        searchFailed = false
        try {
            matches = withContext(Dispatchers.Default) {
                history.searchConversations(search, currentProject?.id, allProjects)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            searchFailed = true
            matches = emptyList()
        }
    }

    Text("Rozmowy: ${history.chats.size} / 200 • Projekty: ${history.projects.size} / 100",
        style = MaterialTheme.typography.bodySmall)
    CollapsibleGraphicSettingsSection("Tworzenie rozmów i projektów") {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onNewChat(currentProject?.id) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Nowa rozmowa") }
        OutlinedButton(onClick = { name = ""; parent = currentProject?.id; newProject = true },
            enabled = !busy, modifier = Modifier.weight(1f)) { Text("Nowy projekt") }
    }
    }
    CollapsibleGraphicSettingsSection("Projekty i podprojekty") {
    OutlinedButton(onClick = { projectId = null; allProjects = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(if (allProjects) "✓ Wszystkie rozmowy" else "Wszystkie rozmowy")
    }
    ProjectChoice(history, currentProject?.id, enabled = !busy) {
        projectId = it; allProjects = false
    }
    currentProject?.let { project ->
        Text(history.projectPath(project.id), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { parent = project.id; name = ""; newProject = true }, enabled = !busy,
                modifier = Modifier.weight(1f)) { Text("Nowy podprojekt") }
            TextButton(onClick = { deleteProject = project.id }, enabled = !busy &&
                history.chats.none { it.projectId == project.id } && history.projects.none { it.parentId == project.id }) {
                Text("Usuń pusty projekt")
            }
        }
        history.projects.filter { it.parentId == project.id }.forEach { child ->
            OutlinedButton(onClick = { projectId = child.id; allProjects = false }, enabled = !busy,
                modifier = Modifier.fillMaxWidth()) { Text("Podprojekt: ${child.name} ›") }
        }
    }
    }
    CollapsibleGraphicSettingsSection("Wybór rozmowy domyślnej") {
        Text(history.chats.firstOrNull { it.id == history.defaultId }?.title ?: "Nie wybrano — otwierana jest ostatnia rozmowa.")
        if (history.defaultId != null) TextButton(onClick = { onChange { it.selectDefault(null) } }, enabled = !busy) { Text("Wyczyść wybór") }
        history.chats.sortedByDescending { it.updatedAt }.forEach { chat ->
            Row {
                RadioButton(selected = history.defaultId == chat.id, onClick = { onChange { it.selectDefault(chat.id) } }, enabled = !busy)
                Text(chat.title, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("Historia rozmów", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(search, { if (it.length <= ASSISTANT_HISTORY_SEARCH_LIMIT) search = it },
        label = { Text("Szukaj w tytułach i wiadomościach") }, singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("assistant-history-search"))
    val visible = matches
    if (visible == null) LinearProgressIndicator(Modifier.fillMaxWidth())
    else if (searchFailed) Text("Nie można przeszukać historii. Zmień zapytanie i spróbuj ponownie.",
        color = MaterialTheme.colorScheme.error)
    else if (visible.isEmpty()) Text("Brak rozmów w wybranym widoku.")
    else Text("Znalezione rozmowy: ${visible.size}", style = MaterialTheme.typography.bodySmall)
    visible.orEmpty().forEach { match ->
        val chat = match.chat
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text((if (chat.id == history.defaultId) "★ " else "") + chat.title,
                    fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(history.projectPath(chat.projectId), style = MaterialTheme.typography.bodySmall)
                Text("${chat.messages.size} wiadomości", style = MaterialTheme.typography.bodySmall)
                match.excerpt?.let { excerpt ->
                    val speaker = if (chat.messages.getOrNull(match.messageIndex ?: -1)?.user == true) "Ty" else "Asystent"
                    Text("$speaker: $excerpt", style = MaterialTheme.typography.bodySmall,
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Button(onClick = { onOpen(match) }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("assistant-open-chat:${chat.id}")) { Text("Otwórz rozmowę") }
                TextButton(onClick = { onChange { it.selectDefault(if (it.defaultId == chat.id) null else chat.id) } }, enabled = !busy) {
                    Text(if (history.defaultId == chat.id) "Odznacz domyślną" else "Ustaw jako domyślną")
                }
                Row {
                    TextButton(onClick = { editChat = chat.id }, enabled = !busy) { Text("Nazwa / projekt") }
                    TextButton(onClick = { deleteChat = chat.id }, enabled = !busy) { Text("Usuń") }
                }
            }
        }
    }
    }
    CollapsibleGraphicSettingsSection("Zarządzanie historią") {
    if (history.chats.isNotEmpty()) OutlinedButton(onClick = { clearAll = true }, enabled = !busy,
        modifier = Modifier.fillMaxWidth()) { Text("Usuń całą historię rozmów") }
    Text("Usunięcie rozmowy nie usuwa osobnych wpisów w centrum powiadomień. Projekty pozostają po wyczyszczeniu historii.",
        style = MaterialTheme.typography.bodySmall)

    }
    if (newProject) AlertDialog(onDismissRequest = { newProject = false }, title = { Text("Nowy projekt lub podprojekt") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { if (it.length <= 80) name = it }, label = { Text("Nazwa projektu") }, singleLine = true)
                Text("Projekt nadrzędny")
                ProjectChoice(history, parent, !busy) { parent = it }
            }
        }, confirmButton = {
            TextButton(enabled = !busy && name.isNotBlank(), onClick = {
                val id = AssistantHistoryStore.newId(); val label = name.trim(); val target = parent
                onChange { it.addProject(id, label, target) }; newProject = false
            }) { Text("Utwórz") }
        }, dismissButton = { TextButton(onClick = { newProject = false }) { Text("Anuluj") } })

    editChat?.let { id ->
        history.chats.firstOrNull { it.id == id }?.let { chat ->
            var title by remember(id) { mutableStateOf(chat.title) }
            var destination by remember(id) { mutableStateOf(chat.projectId) }
            AlertDialog(onDismissRequest = { editChat = null }, title = { Text("Edytuj rozmowę") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(title, { if (it.length <= 80) title = it }, label = { Text("Nazwa") })
                        ProjectChoice(history, destination, !busy) { destination = it }
                    }
                }, confirmButton = {
                    TextButton(enabled = !busy && title.isNotBlank(), onClick = {
                        val label = title.trim(); val target = destination
                        onChange { it.renameChat(id, label).moveChat(id, target) }; editChat = null
                    }) { Text("Zapisz") }
                }, dismissButton = { TextButton(onClick = { editChat = null }) { Text("Anuluj") } })
        }
    }
    deleteChat?.let { id ->
        ConfirmHistoryRemoval("Usuń rozmowę", "Usunąć rozmowę i wszystkie jej wiadomości z historii lokalnej?",
            { deleteChat = null }, { onChange { it.deleteChat(id) }; deleteChat = null })
    }
    deleteProject?.let { id ->
        ConfirmHistoryRemoval("Usuń projekt", "Usunąć pusty projekt?", { deleteProject = null }, {
            onChange { it.deleteProject(id) }; projectId = null; allProjects = true; deleteProject = null
        })
    }
    if (clearAll) ConfirmHistoryRemoval("Usuń wszystkie rozmowy", "Usunąć wszystkie zapisane rozmowy i ustawienie domyślnej rozmowy? Projekty zostaną zachowane.",
        { clearAll = false }, { onChange { it.clearChats() }; clearAll = false })
}

@Composable
private fun ProjectChoice(history: AssistantHistory, id: String?, enabled: Boolean, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(history.projectPath(id?.takeIf { target -> history.projects.any { it.id == target } }) + " ⌄")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Bez projektu / poziom główny") }, onClick = { onSelect(null); expanded = false })
            history.projects.sortedBy { history.projectPath(it.id) }.forEach { project ->
                DropdownMenuItem(text = { Text(history.projectPath(project.id)) }, onClick = { onSelect(project.id); expanded = false })
            }
        }
    }
}

@Composable
private fun ConfirmHistoryRemoval(title: String, description: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onCancel, title = { Text(title) }, text = { Text(description) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Usuń") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Anuluj") } })
}
