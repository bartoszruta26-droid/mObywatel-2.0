// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Non-executable backlog. Existing features elsewhere are not disabled by this catalog. */
internal data class AndroidIntegrationPlanEntry(val id: String, val title: String, val priority: String)

internal object AndroidIntegrationPlan {
    const val status = "W przygotowaniu"
    const val developmentPriority = "AI"
    val entries = listOf(
        AndroidIntegrationPlanEntry("AND-01", "Udostępnianie dokumentów", "P1"),
        AndroidIntegrationPlanEntry("AND-02", "Odbieranie dokumentów", "P1"),
        AndroidIntegrationPlanEntry("AND-03", "Systemowy katalog dokumentów", "P1"),
        AndroidIntegrationPlanEntry("AND-04", "Drukowanie dokumentów", "P1"),
        AndroidIntegrationPlanEntry("AND-05", "Podpisywanie i weryfikacja PDF", "P1"),
        AndroidIntegrationPlanEntry("AND-06", "OCR, zdjęcia i skany", "P1"),
        AndroidIntegrationPlanEntry("AND-07", "Kontakty Androida", "P2"),
        AndroidIntegrationPlanEntry("AND-08", "Kalendarz Androida", "P2"),
        AndroidIntegrationPlanEntry("AND-09", "Skróty aplikacji", "P2"),
        AndroidIntegrationPlanEntry("AND-10", "Widżety Androida", "P2"),
        AndroidIntegrationPlanEntry("AND-11", "Kafelki szybkich ustawień", "P2"),
        AndroidIntegrationPlanEntry("AND-12", "Biometria i Android Keystore", "P2"),
        AndroidIntegrationPlanEntry("AND-13", "Powiadomienia i zadania okresowe", "P2"),
        AndroidIntegrationPlanEntry("AND-14", "Autofill i Credential Manager", "P3"),
        AndroidIntegrationPlanEntry("AND-15", "Bluetooth, BLE, NFC i Quick Share", "P3"),
        AndroidIntegrationPlanEntry("AND-16", "App Links i Deep Links", "P2"),
        AndroidIntegrationPlanEntry("AND-17", "Głos, ASR i TTS", "AI"),
        AndroidIntegrationPlanEntry("AND-18", "Integracja usług i automatyzacji", "P3"),
        AndroidIntegrationPlanEntry("AND-19", "Mapy, edytory i komunikatory", "P3"),
        AndroidIntegrationPlanEntry("AND-20", "Wymiana między aplikacjami", "P3")
    )
}

@Composable
internal fun AndroidIntegrationPlanSection() {
    CollapsibleGraphicSettingsSection("Integracja z Androidem — w przygotowaniu") {
        Text("Priorytet rozwoju: AI. Poniższe rozszerzenia są zaplanowane; istniejące funkcje pozostają dostępne.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AndroidIntegrationPlan.entries.forEach { entry ->
            // No onClick, intent, provider, or permission request in this scaffold.
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(entry.title, style = MaterialTheme.typography.bodyMedium)
                    Text(AndroidIntegrationPlan.status, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
