// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun UnFormsDirectory(onOpenExternal: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf<UnFormKind?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Formularze i procedury ONZ", style = MaterialTheme.typography.titleMedium)
            Text("Oryginalne formularze i aktualne instrukcje otwierają się w zewnętrznej przeglądarce. Aplikacja nie wysyła zgłoszeń i nie nadaje statusów.")
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Zwiń katalog" else "Rozwiń katalog") }
            if (expanded) {
                OutlinedTextField(value = query, onValueChange = { query = it.take(200) },
                    label = { Text("Szukaj formularza lub procedury") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { kind = null; query = "" }) { Text("Wyczyść filtry") }
                listOf(null to "Wszystkie", UnFormKind.SUBMISSION_PORTAL to "Portale zgłoszeń",
                    UnFormKind.PROCEDURE_GUIDANCE to "Instrukcje", UnFormKind.EVENT_PORTAL to "Wydarzenia",
                    UnFormKind.MODEL_FORM to "Formularze źródłowe", UnFormKind.REFERENCE_ONLY to "Materiały poglądowe").forEach { (value, label) ->
                    Row {
                        RadioButton(selected = kind == value, onClick = { kind = value })
                        TextButton(onClick = { kind = value }) { Text(label) }
                    }
                }
                val sources = UnFormsCatalog.list(query, kind)
                UnLocalPdfReviewPanel()
                Text("Wyniki: ${sources.size}")
                sources.forEach { source ->
                    Text(source.title, style = MaterialTheme.typography.titleSmall)
                    Text(source.institution + " · " + when (source.kind) {
                        UnFormKind.SUBMISSION_PORTAL -> "Portal zgłoszeń"
                        UnFormKind.PROCEDURE_GUIDANCE -> "Instrukcja urzędowa"
                        UnFormKind.EVENT_PORTAL -> "Portal wydarzeń"
                        UnFormKind.MODEL_FORM -> "Formularz źródłowy"
                        UnFormKind.REFERENCE_ONLY -> "Wyłącznie poglądowy — nie składać"
                    })
                    Text(source.note)
                    OutlinedButton(onClick = {
                        UnFormsCatalog.officialUri(source.id)?.let { onOpenExternal(it.toASCIIString()) }
                    }) { Text("Otwórz oficjalne źródło") }
                }
            }
        }
    }
}
