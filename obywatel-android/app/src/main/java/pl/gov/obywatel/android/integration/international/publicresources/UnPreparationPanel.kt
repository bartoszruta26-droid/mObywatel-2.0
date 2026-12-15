// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun UnPreparationPanel() {
    var expanded by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf(UnPreparationSession.empty()) }
    var showReport by remember { mutableStateOf(false) }
    var showAll by remember { mutableStateOf(false) }
    var onlyRemaining by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<UnPreparationTextExport?>(null) }
    var writing by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf("") }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val snapshot = pending
        pending = null
        if (uri == null) exportMessage = "Anulowano zapis."
        else if (snapshot == null || uri.scheme != "content") exportMessage = "Brak danych do zapisu."
        else {
            writing = true
            scope.launch {
                try {
                    val ok = withContext(Dispatchers.IO) {
                        snapshot.write { context.contentResolver.openOutputStream(uri, "wt") }
                    }
                    exportMessage = if (ok) "Zapisano plik TXT." else "Nie udało się zapisać pełnego pliku."
                } finally { writing = false }
            }
        }
    }
    fun export(combined: Boolean) {
        if (writing || pending != null) return
        val snapshot = UnPreparationTextExport.create(session, combined) ?: return
        pending = snapshot
        exportMessage = ""
        try { createDocument.launch(snapshot.fileName) }
        catch (_: Exception) { pending = null; exportMessage = "Nie można otworzyć wyboru miejsca zapisu." }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Przygotowanie własnego pisma do ONZ", style = MaterialTheme.typography.titleMedium)
            Text("Prywatna lista pomocnicza, bez danych osobowych i bez wysyłania. Zaznaczenie pozycji nie potwierdza dopuszczalności ani przyjęcia wniosku. Stan jest tylko w bieżącej sesji.")
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Zwiń listę" else "Rozwiń listę przygotowawczą") }
            if (expanded) {
                UnPreparationCatalog.guides.forEach { guide ->
                    Row {
                        RadioButton(selected = session.selectedId == guide.id, onClick = {
                            session = session.select(guide.id)
                        })
                        TextButton(onClick = {
                            session = session.select(guide.id)
                        }) { Text("${guide.title} · ${session.count(guide.id)}/${guide.tasks.size}") }
                    }
                }
                Text("Łącznie sprawdzone: ${session.totalChecked()}/${UnPreparationCatalog.guides.sumOf { it.tasks.size }}")
                TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) "Ukryj podsumowanie zbiorcze" else "Pokaż podsumowanie zbiorcze")
                }
                OutlinedButton(enabled = !writing && pending == null, onClick = { export(true) }) { Text("Zapisz wszystkie listy (TXT)") }
                Text("Miejsce zapisu wybiera użytkownik; dostawca dokumentów może synchronizować plik.")
                if (writing) Text("Zapisywanie…")
                if (exportMessage.isNotEmpty()) Text(exportMessage)
                if (showAll) {
                    androidx.compose.foundation.text.selection.SelectionContainer { Text(UnPreparationReport.all(session)) }
                }
                session.current?.let { current ->
                    Text("Sprawdzone: ${current.checked.size}/${current.total}")
                    Row {
                        Checkbox(checked = onlyRemaining, onCheckedChange = { onlyRemaining = it })
                        Text("Tylko niezaznaczone", Modifier.padding(top = 12.dp))
                    }
                    val tasks = UnPreparationReport.visibleTasks(current, onlyRemaining)
                    if (tasks.isEmpty()) Text("Brak niezaznaczonych pozycji.")
                    tasks.forEach { task ->
                        Row {
                            Checkbox(checked = task.id in current.checked, onCheckedChange = {
                                session = session.toggle(task.id)
                            })
                            Text(task.label, Modifier.padding(top = 12.dp))
                        }
                    }
                    TextButton(onClick = { showReport = !showReport }) {
                        Text(if (showReport) "Ukryj podsumowanie" else "Pokaż podsumowanie tekstowe")
                    }
                    OutlinedButton(enabled = !writing && pending == null, onClick = { export(false) }) { Text("Zapisz bieżącą listę (TXT)") }
                    if (showReport) {
                        UnPreparationReport.text(current)?.let {
                            androidx.compose.foundation.text.selection.SelectionContainer { Text(it) }
                        }
                    }
                    TextButton(onClick = { session = session.clearCurrent() }) { Text("Wyczyść listę") }
                    TextButton(onClick = { session = session.clearAll() }) { Text("Wyczyść wszystkie listy") }
                }
            }
        }
    }
}
