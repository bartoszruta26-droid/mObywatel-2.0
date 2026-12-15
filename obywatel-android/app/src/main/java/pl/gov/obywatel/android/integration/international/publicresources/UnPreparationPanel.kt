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
    var progress by remember { mutableStateOf<UnPreparationProgress?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Przygotowanie własnego pisma do ONZ", style = MaterialTheme.typography.titleMedium)
            Text("Prywatna lista pomocnicza, bez danych osobowych i bez wysyłania. Zaznaczenie pozycji nie potwierdza dopuszczalności ani przyjęcia wniosku. Stan jest tylko w bieżącej sesji.")
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Zwiń listę" else "Rozwiń listę przygotowawczą") }
            if (expanded) {
                UnPreparationCatalog.guides.forEach { guide ->
                    Row {
                        RadioButton(selected = progress?.guideId == guide.id, onClick = {
                            if (progress?.guideId != guide.id) progress = UnPreparationProgress.start(guide.id)
                        })
                        TextButton(onClick = {
                            if (progress?.guideId != guide.id) progress = UnPreparationProgress.start(guide.id)
                        }) { Text(guide.title) }
                    }
                }
                progress?.let { current ->
                    Text("Sprawdzone: ${current.checked.size}/${current.total}")
                    UnPreparationCatalog.find(current.guideId)?.tasks?.forEach { task ->
                        Row {
                            Checkbox(checked = task.id in current.checked, onCheckedChange = {
                                progress = progress?.toggle(task.id)
                            })
                            Text(task.label, Modifier.padding(top = 12.dp))
                        }
                    }
                    TextButton(onClick = { progress = progress?.clear() }) { Text("Wyczyść listę") }
                }
            }
        }
    }
}
