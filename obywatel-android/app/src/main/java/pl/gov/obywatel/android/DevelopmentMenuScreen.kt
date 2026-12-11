// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Informational pages only. No permissions, network, clinical data or external actions. */
@Composable
internal fun DevelopmentMenuScreen(onBack: () -> Unit, embedded: Boolean = false) {
    var query by rememberSaveable { mutableStateOf("") }
    val scroll = rememberScrollState()
    BackHandler(enabled = !embedded) { onBack() }
    val visible = remember(query) { DevelopmentMenuPlan.filtered(query) }
    Column((if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize().verticalScroll(scroll).padding(18.dp))
        .testTag("development-menu-screen"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!embedded) TextButton(onClick = onBack) { Text("‹ Powrót do ustawień") }
        Text("Centrum rozwoju", style = MaterialTheme.typography.headlineSmall)
        Text("Plan / do weryfikacji. Nie zastępuje działających funkcji i nie zmienia ich dostępności.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(value = query, onValueChange = { query = it.take(200) },
            label = { Text("Szukaj funkcji rozwojowej") }, singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().testTag("development-menu-search"),
            trailingIcon = {
                if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Wyczyść") }
            })
        Text("Pozycje: ${visible.sumOf { it.entries.size }} / ${DevelopmentMenuPlan.sections.sumOf { it.entries.size }}",
            style = MaterialTheme.typography.bodySmall)
        if (visible.isEmpty()) Text("Nie znaleziono funkcji.")
        visible.forEach { section ->
            key(section.masterId) {
                val rows: @Composable () -> Unit = {
                    section.entries.forEach { entry ->
                        key(entry.id) {
                            InlineMenuEntry(entry.title, "${section.masterId} • ${section.priority} • ${DevelopmentMenuPlan.status}",
                                "development-menu-${entry.id}") {
                                Column(Modifier.fillMaxWidth().testTag("development-menu-detail"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(DevelopmentMenuPlan.status, style = MaterialTheme.typography.titleSmall)
                                    Text("Obszar roadmapy: ${entry.masterId}")
                                    Text("Identyfikator menu: ${entry.id}")
                                    Text("Opis planu, nie uruchomienie funkcji. Istniejące narzędzia pozostają w dotychczasowych miejscach.")
                                    if (entry.masterId in setOf("MASTER-05", "MASTER-06")) {
                                        Text("Moduły medyczne wymagają walidacji, odrębnych zgód i zabezpieczeń. Do czasu odbioru używane są dane syntetyczne.")
                                    }
                                }
                            }
                        }
                    }
                }
                if (query.isBlank()) {
                    CollapsibleGraphicSettingsSection(section.title) { rows() }
                } else {
                    Text(section.title, style = MaterialTheme.typography.titleMedium)
                    rows()
                }
            }
        }
    }
}
