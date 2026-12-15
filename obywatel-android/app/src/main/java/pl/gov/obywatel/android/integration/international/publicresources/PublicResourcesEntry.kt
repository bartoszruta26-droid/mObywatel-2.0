// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PublicResourcesEntry(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<PopulationImportResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var browserError by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            result = null
            busy = true
            scope.launch {
                try {
                    result = withContext(Dispatchers.IO) {
                        if (uri.scheme != "content") PopulationImportResult(PopulationImportStatus.READ_ERROR)
                        else try {
                            PopulationFileImport.read { context.contentResolver.openInputStream(uri) }
                        } catch (_: IllegalArgumentException) {
                            PopulationImportResult(PopulationImportStatus.READ_ERROR)
                        }
                    }
                } finally {
                    busy = false
                }
            }
        }
    }
    PublicResourcePanel(onOpenExternal = { url ->
        browserError = false
        try { uriHandler.openUri(url) } catch (_: Exception) { browserError = true }
    }, onBack = onBack, populationContent = {
        if (browserError) Text("Nie można otworzyć przeglądarki.")
        UnPreparationPanel()
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dane statystyczne UNHCR", style = MaterialTheme.typography.titleMedium)
                Text("Wybierz wcześniej pobrany plik JSON (do 500 000 bajtów). Aplikacja nie pobiera ani nie wysyła danych automatycznie. Dostawca wybranego pliku może korzystać z sieci.")
                OutlinedButton(enabled = !busy, onClick = {
                    try { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                    catch (_: Exception) { result = PopulationImportResult(PopulationImportStatus.READ_ERROR) }
                }) { Text("Wybierz plik danych") }
                if (busy) Text("Odczytywanie pliku…")
                result?.let { imported ->
                    Text(when (imported.status) {
                        PopulationImportStatus.AVAILABLE -> "Podgląd danych"
                        PopulationImportStatus.TOO_LARGE -> "Plik przekracza limit rozmiaru."
                        PopulationImportStatus.INVALID_DATA -> "Nieobsługiwany format lub nieprawidłowe dane."
                        PopulationImportStatus.READ_ERROR -> "Nie można odczytać wybranego pliku."
                    })
                    imported.page?.let { UnhcrPopulationPreview(it) }
                    TextButton(enabled = !busy, onClick = { result = null }) { Text("Wyczyść podgląd") }
                }
            }
        }
    })
}
