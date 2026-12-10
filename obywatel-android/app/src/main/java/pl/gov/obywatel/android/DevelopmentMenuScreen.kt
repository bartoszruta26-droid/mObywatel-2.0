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
internal fun DevelopmentMenuScreen(onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = DevelopmentMenuPlan.find(selectedId)
    val scroll = rememberScrollState()
    BackHandler { if (selected != null) selectedId = null else onBack() }
    if (selected != null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)
            .testTag("development-menu-detail"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = { selectedId = null }) { Text("‹ Powrót do planu") }
            Text(selected.title, style = MaterialTheme.typography.headlineSmall)
            IntegrationInfoCard(DevelopmentMenuPlan.status) {
                Text("Obszar roadmapy: ${selected.masterId}")
                Text("Identyfikator menu: ${selected.id}")
                Text("Ta strona opisuje zakres rozwoju. Nie uruchamia operacji i nie potwierdza gotowości funkcji.")
                Text("Istniejące narzędzia pozostają dostępne w dotychczasowych miejscach.")
                if (selected.masterId in setOf("MASTER-05", "MASTER-06")) {
                    Text("Moduły medyczne wymagają walidacji oraz odrębnych zgód i zabezpieczeń. Do czasu odbioru używane są dane syntetyczne.")
                }
            }
        }
        return
    }
    val visible = remember(query) { DevelopmentMenuPlan.filtered(query) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(18.dp)
        .testTag("development-menu-screen"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("‹ Powrót do ustawień") }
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
            val rows: @Composable () -> Unit = {
                section.entries.forEach { entry ->
                    IntegrationFeatureTile(entry.title, "${section.masterId} • ${section.priority}",
                        modifier = Modifier.testTag("development-menu-${entry.id}"),
                        iconRes = when (section.masterId) {
                            "MASTER-09" -> R.drawable.lib_ic_cloud
                            "MASTER-04", "MASTER-11" -> R.drawable.lib_ic_settings
                            else -> R.drawable.lib_ic_document
                        },
                        onClick = { selectedId = entry.id })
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
