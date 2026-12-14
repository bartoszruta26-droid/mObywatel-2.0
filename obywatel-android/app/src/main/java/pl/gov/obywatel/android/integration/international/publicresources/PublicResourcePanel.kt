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
internal fun PublicResourcePanel(onOpenExternal: (String) -> Unit, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val resources = PublicResourceCatalog.list(query = query)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Źródła międzynarodowe", style = MaterialTheme.typography.headlineSmall)
        Text("Odsyłacze do zewnętrznych źródeł. Aplikacja nie jest usługą ONZ.")
        OutlinedTextField(value = query, onValueChange = { query = it.take(200) },
            label = { Text("Szukaj źródła") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
        TextButton(onClick = onBack) { Text("Powrót") }
    }
}
