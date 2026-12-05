// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun LocalExpiryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    val result by produceState<Result<LocalExpirySummary>?>(null, context, revision) {
        value = null
        value = withContext(Dispatchers.IO) {
            runCatching { LocalExpiryCatalog.summarize(DemoIdentityStore.loadStrict(context), LocalDate.now()) }
        }
    }
    LocalExpiryContent(result, onBack, onRefresh = { revision++ })
}

@Composable
internal fun LocalExpiryContent(state: Result<LocalExpirySummary>?, onBack: () -> Unit, onRefresh: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Wstecz") }
        Text("Terminy dokumentów", style = MaterialTheme.typography.headlineSmall)
        Text("Daty pochodzą z danych zapisanych lokalnie. Nie potwierdzają autentyczności ani ważności prawnej dokumentów.",
            style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onRefresh) { Text("Odśwież terminy") }
        when {
            state == null -> Text("Wczytywanie terminów…")
            state.isFailure -> Text("Nie można odczytać danych lokalnych.", color = MaterialTheme.colorScheme.error)
            else -> {
                val summary = state.getOrThrow()
                Text("Najbliższe 90 dni (${summary.upcoming.size})", style = MaterialTheme.typography.titleMedium)
                if (summary.upcoming.isEmpty()) Text("Nie znaleziono zapisanych terminów w tym zakresie.")
                summary.upcoming.forEach { entry -> ExpiryEntryCard(entry) }
                Text("Terminy minione (${summary.expired.size})", style = MaterialTheme.typography.titleMedium)
                if (summary.expired.isEmpty()) Text("Nie znaleziono minionych terminów.")
                summary.expired.forEach { entry -> ExpiryEntryCard(entry) }
                if (summary.unknownCount > 0) Text("Nieczytelne daty: ${summary.unknownCount}. Sprawdź dane w edytorze.")
                Text("Zestawienie obejmuje rozpoznane pola profilu, nie wszystkie dokumenty i załączniki. Powiadomienia systemowe nie są jeszcze włączone.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ExpiryEntryCard(entry: LocalExpiryEntry) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.label, style = MaterialTheme.typography.titleSmall)
            Text(entry.date.format(DateTimeFormatter.ofPattern("dd.MM.uuuu")))
            Text(when {
                entry.daysRemaining < 0 -> "Termin minął: ${-entry.daysRemaining} dni temu"
                entry.daysRemaining == 0L -> "Termin dzisiaj"
                else -> "Pozostało dni: ${entry.daysRemaining}"
            }, color = if (entry.daysRemaining <= 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
    }
}
