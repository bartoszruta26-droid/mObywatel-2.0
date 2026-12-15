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
    var bookmarks by remember { mutableStateOf(OdsSessionBookmarks.empty()) }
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
                OutlinedButton(enabled = odsReference != null &&
                    bookmarks.entries.size < OdsSessionBookmarks.MAX_BOOKMARKS &&
                    bookmarks.entries.none { it == odsReference }, onClick = {
                    bookmarks = bookmarks.add(symbol, language)
                }) { Text("Dodaj zakładkę") }
                Text("Zakładki tej sesji: ${bookmarks.entries.size}/${OdsSessionBookmarks.MAX_BOOKMARKS}")
                Text("Zakładki nie są zapisywane po opuszczeniu ekranu.")
                bookmarks.entries.forEach { reference ->
                    Text("${reference.symbol} · ${reference.language.path.uppercase()}")
                    Row {
                        TextButton(onClick = { onOpenExternal(reference.officialLink.toASCIIString()) }) { Text("Otwórz") }
                        TextButton(onClick = { bookmarks = bookmarks.remove(reference) }) { Text("Usuń") }
                    }
                }
                if (bookmarks.entries.isNotEmpty()) {
                    TextButton(onClick = { bookmarks = bookmarks.clear() }) { Text("Wyczyść zakładki") }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Zbiory danych i dokumentacja", style = MaterialTheme.typography.titleMedium)
                Text("OHCHR udostępnia zbiór zaleceń UHRI w JSON i Excel. Aplikacja nie importuje jeszcze pełnego zbioru.")
                OutlinedButton(onClick = { onOpenExternal("https://uhri.ohchr.org/en/our-data-api") }) {
                    Text("OHCHR — dane i API")
                }
                OutlinedButton(onClick = { onOpenExternal("https://refugeedata.unhcr.org/en/documentation/technical-reference/api/") }) {
                    Text("UNHCR — dokumentacja API")
                }
            }
        }
        UnFormsDirectory(onOpenExternal)
        populationContent?.invoke()
        TextButton(onClick = onBack) { Text("Powrót") }
    }
}

/** A local imported page is not authenticated by this view. No automatic fetch or paging. */
@Composable
internal fun UnhcrPopulationPreview(page: UnhcrPopulationPage) {
    var country by remember(page) { mutableStateOf("") }
    var period by remember(page) { mutableStateOf("") }
    var populationType by remember(page) { mutableStateOf("") }
    var includeMissing by remember(page) { mutableStateOf(true) }
    val visible = PopulationPageView.filter(page, PopulationPageFilter(country, period, populationType, includeMissing))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Statystyki migracyjne — lokalny podgląd", style = MaterialTheme.typography.titleMedium)
        Text(page.attribution)
        Text("Strona ${page.page} · ${page.records.size} rekordów")
        if (page.hasNext) Text("Dane niepełne: istnieją dalsze strony.")
        Text("Dane z importu; pochodzenie pliku nie zostało uwierzytelnione.")
        OutlinedTextField(value = country, onValueChange = { country = it.take(32) },
            label = { Text("Kod kraju") }, supportingText = { Text(PopulationPageView.countries(page).take(12).joinToString(", ")) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = period, onValueChange = { period = it.take(7) },
            label = { Text("Okres") }, supportingText = { Text(PopulationPageView.periods(page).take(12).joinToString(", ")) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = populationType, onValueChange = { populationType = it.take(32) },
            label = { Text("Typ populacji") }, supportingText = { Text(PopulationPageView.types(page).take(12).joinToString(", ")) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Row {
            Checkbox(checked = includeMissing, onCheckedChange = { includeMissing = it })
            Text("Pokaż również brakujące wartości", modifier = Modifier.padding(top = 12.dp))
        }
        TextButton(onClick = { country = ""; period = ""; populationType = ""; includeMissing = true }) { Text("Wyczyść filtry") }
        Text("Widoczne rekordy: ${visible.size} z ${page.records.size} na tej stronie")
        if (visible.isEmpty()) Text("Brak wyników dla wybranych filtrów.")
        visible.forEach { record ->
            Text("${record.period} · ${record.countryLabel} · ${record.populationType}")
            Text(record.observedValue?.toPlainString()?.let { "$it [${record.unitMeasure}; mnożnik ${record.unitMultiplier.toPlainString()}; ${record.unitComponent}]" } ?: "Brak wartości")
        }
    }
}
