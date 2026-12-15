// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Receives only review metadata. Raw clinical files are never held in this UI state. */
@Composable
internal fun HealthReferencePanel(
    review: FhirLocalReviewResult?,
    reference: HealthClassificationReference?,
    onSelectLocalFile: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onBack: () -> Unit,
    onSelectClassificationFile: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    busy: Boolean = false,
    statusMessage: String? = null,
    whoEntityId: String? = null,
    onSelectWhoFile: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Klasyfikacje i dokumentacja zdrowotna", style = MaterialTheme.typography.headlineSmall)
        Text("Prywatny podgląd lokalny. Nie stanowi diagnozy ani potwierdzenia dokumentu przez WHO.")
        HealthReferenceSystem.values().forEach { system ->
            OutlinedButton(onClick = { onOpenExternal(system.officialUrl) }) { Text(system.name.replace('_', ' ')) }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("WHO — wydanie ${Who2026ReleaseLanguages.RELEASE}", style = MaterialTheme.typography.titleMedium)
                Text("ICD-11: ${Who2026ReleaseLanguages.published(HealthReferenceSystem.ICD11).joinToString(", ")}")
                Text("ICF: ${Who2026ReleaseLanguages.published(HealthReferenceSystem.ICF).joinToString(", ")}")
                Text("W zestawieniu tego wydania nie ma opublikowanego polskiego tłumaczenia; niemiecki ICD-11 jest wersją wstępną. Sprawdź bieżący stan WHO.")
                OutlinedButton(onClick = { onOpenExternal(Who2026ReleaseLanguages.documentation()) }) { Text("Dostępne wersje i języki WHO") }
            }
        }
        if (reference != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Zaimportowane metadane klasyfikacji")
                    Text("${reference.system.name} · ${reference.release} · ${reference.code}")
                    Text(reference.originalLabel)
                    whoEntityId?.let { Text("Deklarowany identyfikator WHO: $it") }
                    Text("Język: ${reference.language}. Źródło i etykieta nie zostały uwierzytelnione.")
                }
            }
        }
        OutlinedButton(enabled = !busy, onClick = onSelectLocalFile) { Text("Wybierz lokalny plik FHIR") }
        onSelectClassificationFile?.let { select ->
            OutlinedButton(enabled = !busy, onClick = select) { Text("Wybierz plik metadanych ICD-11 / ICF") }
        }
        onSelectWhoFile?.let { select ->
            OutlinedButton(enabled = !busy, onClick = select) { Text("Wybierz odpowiedź WHO JSON-LD") }
        }
        if (busy) Text("Odczytywanie pliku…")
        statusMessage?.let { Text(it) }
        onClear?.let { clear ->
            TextButton(enabled = !busy, onClick = clear) { Text("Wyczyść podglądy") }
        }
        if (review != null) {
            Text(when (review.status) {
                FhirReviewStatus.PREVIEW_AVAILABLE -> "Podgląd struktury — nie pełna walidacja FHIR"
                FhirReviewStatus.TOO_LARGE -> "Plik przekracza limit podglądu"
                FhirReviewStatus.INVALID_STRUCTURE -> "Nieprawidłowa struktura JSON"
                FhirReviewStatus.UNSUPPORTED_BUNDLE_TYPE -> "Nieobsługiwany rodzaj pakietu"
                FhirReviewStatus.UNSUPPORTED_RESOURCE -> "Nieobsługiwany typ zasobu"
            })
            review.summary?.takeIf { review.status == FhirReviewStatus.PREVIEW_AVAILABLE }?.let { summary ->
                Text("Liczba wpisów: ${summary.totalEntries}")
                review.reportedTotal?.let { Text("Łączna liczba wyników deklarowana w pakiecie: $it") }
                if (review.hasNextPage) Text("Pakiet wskazuje dalszą stronę wyników. Nie pobieramy jej automatycznie.")
                summary.counts.toSortedMap().forEach { (type, count) -> Text("$type: $count") }
            }
        }
        TextButton(onClick = onBack) { Text("Powrót") }
    }
}
