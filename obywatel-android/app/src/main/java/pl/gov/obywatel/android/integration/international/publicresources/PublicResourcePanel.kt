// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Read-only public information panel. The caller handles navigation and opening external URLs. */
@Composable
internal fun PublicResourcePanel(
    onOpenExternal: (String) -> Unit,
    onBack: () -> Unit,
    populationContent: (@Composable () -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<PublicResourceCategory?>(null) }
    var symbol by remember { mutableStateOf("") }
    var language by remember { mutableStateOf(UnDocumentLanguage.ENGLISH) }
    val resources = PublicResourceCatalog.list(category = category, query = query)
    val odsReference = OdsDocumentReference.parse(symbol, language)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Źródła międzynarodowe", style = MaterialTheme.typography.headlineSmall)
        Text("Odsyłacze do zewnętrznych źródeł. Aplikacja nie jest usługą ONZ.")
        OutlinedTextField(value = query, onValueChange = { query = it.take(200) },
            label = { Text("Szukaj źródła") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Kategoria", style = MaterialTheme.typography.titleSmall)
        val categories = listOf(null to "Wszystkie", PublicResourceCategory.LAW to "Prawo",
            PublicResourceCategory.TERMINOLOGY to "Terminologia", PublicResourceCategory.MIGRATION to "Migracja",
            PublicResourceCategory.HUMAN_RIGHTS to "Prawa człowieka")
        categories.forEach { (value, label) ->
            Row {
                RadioButton(selected = category == value, onClick = { category = value })
                TextButton(onClick = { category = value }) { Text(label) }
            }
        }
        if (resources.isEmpty()) Text("Brak wyników.")
        resources.forEach { source ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(source.name, style = MaterialTheme.typography.titleMedium)
                    Text(source.organization)
                    Text(if (source.access == ResourceAccess.PUBLIC_DATA_DOCUMENTATION) "Informacje o danych publicznych" else "Oficjalny portal")
                    OutlinedButton(onClick = { PublicResourceCatalog.officialUri(source.id)?.let { onOpenExternal(it.toASCIIString()) } }) {
                        Text("Otwórz źródło")
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dokument ODS", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = symbol, onValueChange = { symbol = it.take(120) },
                    label = { Text("Symbol dokumentu, np. A/RES/55/2") }, singleLine = true,
                    isError = symbol.isNotBlank() && odsReference == null, modifier = Modifier.fillMaxWidth())
                Text("Język dokumentu")
                UnDocumentLanguage.values().forEach { option ->
                    Row {
                        RadioButton(selected = language == option, onClick = { language = option })
                        TextButton(onClick = { language = option }) { Text(option.path.uppercase()) }
                    }
                }
                Text("Sprawdzenie formatu symbolu nie potwierdza istnienia dokumentu.")
                OutlinedButton(enabled = odsReference != null,
                    onClick = { odsReference?.officialLink?.let { onOpenExternal(it.toASCIIString()) } }) {
                    Text("Otwórz dokument w ODS")
                }
            }
        }
        populationContent?.invoke()
        TextButton(onClick = onBack) { Text("Powrót") }
    }
}

/** A local imported page is not authenticated by this view. No automatic fetch or paging. */
@Composable
internal fun UnhcrPopulationPreview(page: UnhcrPopulationPage) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Statystyki migracyjne — lokalny podgląd", style = MaterialTheme.typography.titleMedium)
        Text(page.attribution)
        Text("Strona ${page.page} · ${page.records.size} rekordów")
        if (page.hasNext) Text("Dane niepełne: istnieją dalsze strony.")
        Text("Dane z importu; pochodzenie pliku nie zostało uwierzytelnione.")
        page.records.forEach { record ->
            Text("${record.period} · ${record.countryLabel} · ${record.populationType}")
            Text(record.observedValue?.toPlainString()?.let { "$it [${record.unitMeasure}; mnożnik ${record.unitMultiplier.toPlainString()}; ${record.unitComponent}]" } ?: "Brak wartości")
        }
    }
}
