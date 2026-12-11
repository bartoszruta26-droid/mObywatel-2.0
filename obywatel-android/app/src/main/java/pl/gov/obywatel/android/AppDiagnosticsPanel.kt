// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun AppDiagnosticsPanel() {
    val log = AppDiagnostics.log
    val state by log.state.collectAsState()
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxWidth().padding(16.dp).testTag("app-diagnostics-panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Rejestr diagnostyczny", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Rejestr lokalny bieżącej sesji. Maksymalnie 300 zdarzeń; restart procesu usuwa historię. Bez haseł, adresów e-mail, nazw serwerów i treści wiadomości. Wybierz poziom i ponów test poczty.",
            style = MaterialTheme.typography.bodySmall)
        DiagnosticLevel.entries.forEach { level ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = state.level == level, onClick = { log.setLevel(level) },
                    modifier = Modifier.testTag("diagnostics-level-" + level.name))
                Text(when (level) {
                    DiagnosticLevel.OFF -> "OFF — wyłącz rejestrowanie"
                    DiagnosticLevel.ERROR -> "ERROR — błędy"
                    DiagnosticLevel.DEBUG -> "DEBUG — wyniki i czas operacji"
                    DiagnosticLevel.VERBOSE -> "VERBOSE — także rozpoczęcie etapów"
                })
            }
        }
        Text("Zdarzenia: " + state.events.size)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = state.events.isNotEmpty(), onClick = {
                clipboard.setText(AnnotatedString(log.report()))
            }) { Text("Kopiuj raport") }
            TextButton(enabled = state.events.isNotEmpty(), onClick = { log.clear() }) { Text("Wyczyść") }
        }
        if (state.events.isEmpty()) Text("Brak zdarzeń. Uruchom test połączenia z pocztą.")
        else {
            Text("Najnowsze 40 zdarzeń; kopiowanie obejmuje cały rejestr.",
                style = MaterialTheme.typography.bodySmall)
            state.events.takeLast(40).asReversed().forEach { event ->
                Text(event.reportLine(), style = MaterialTheme.typography.bodySmall,
                    color = if (event.level == DiagnosticLevel.ERROR) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
