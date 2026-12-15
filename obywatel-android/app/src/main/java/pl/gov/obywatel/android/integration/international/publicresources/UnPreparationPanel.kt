// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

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
