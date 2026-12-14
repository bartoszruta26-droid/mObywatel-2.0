// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

@Composable
internal fun InternationalServicesEntry(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    var consent by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<LocalSandboxOutcome?>(null) }
    var browserError by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Integracje międzynarodowe", style = MaterialTheme.typography.headlineSmall)
        Text("Dokumentacja i demonstracje lokalne. Brak połączenia z usługami produkcyjnymi lub uprawnień instytucjonalnych.")
        Row {
            Checkbox(checked = consent, onCheckedChange = { consent = it; if (!it) outcome = null })
            Text("Zgadzam się na lokalny podgląd danych syntetycznych.", modifier = Modifier.padding(top = 12.dp))
        }
        IntegrationCapabilities.all().forEach { capability ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(when (capability.service) {
                        ExternalService.INJI -> "Inji"
                        ExternalService.GENIE -> "GENIE.AI"
                        ExternalService.GOVSTACK -> "GovStack"
                        ExternalService.WHO_GDHCN -> "WHO GDHCN"
                        ExternalService.UN_DIGITAL_ID -> "UN Digital ID"
                    }, style = MaterialTheme.typography.titleMedium)
                    Text(capability.description)
                    Text(if (capability.availability == CapabilityAvailability.OFFLINE_SANDBOX)
                        "Lokalna próbka testowa" else "Wyłącznie dokumentacja")
                    OutlinedButton(onClick = {
                        browserError = false
                        try { uriHandler.openUri(capability.source) } catch (_: Exception) { browserError = true }
                    }) { Text("Dokumentacja") }
                    if (capability.availability == CapabilityAvailability.OFFLINE_SANDBOX) {
                        OutlinedButton(enabled = consent, onClick = {
                            outcome = IntegrationSandboxExamples.run(capability.service, enabled = true, consent = consent)
                        }) { Text("Uruchom lokalną próbkę") }
                    }
                }
            }
        }
        if (browserError) Text("Nie można otworzyć przeglądarki.")
        outcome?.let { result ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Wynik demonstracyjny — dane syntetyczne", style = MaterialTheme.typography.titleMedium)
                    when (result) {
                        is LocalSandboxOutcome.Answer -> {
                            Text(result.preview.text)
                            result.preview.sources.forEach { Text("${it.label}: ${it.reference}") }
                            Text("Źródła nie zostały zweryfikowane.")
                        }
                        is LocalSandboxOutcome.Catalogue -> result.preview.entries.forEach { entry ->
                            Text(entry.title)
                            Text(entry.description)
                        }
                        is LocalSandboxOutcome.Refused -> Text("Operacja niedostępna: ${result.decision.name}")
                        LocalSandboxOutcome.NotImplemented -> Text("Brak lokalnej próbki.")
                        LocalSandboxOutcome.InvalidFixture -> Text("Nieprawidłowa próbka testowa.")
                    }
                    TextButton(onClick = { outcome = null }) { Text("Wyczyść wynik") }
                }
            }
        }
        GenieProtocolDemoPanel(consent)
        OpenApiLocalReviewPanel()
        TextButton(onClick = onBack) { Text("Powrót") }
    }
}
