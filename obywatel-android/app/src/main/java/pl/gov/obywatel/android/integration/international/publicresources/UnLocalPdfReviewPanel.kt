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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun UnLocalPdfReviewPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<UnPdfResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var expected by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            result = null
            expected = ""
            busy = true
            scope.launch {
                try {
                    result = withContext(Dispatchers.IO) {
                        if (uri.scheme != "content") UnPdfResult(UnPdfStatus.READ_ERROR)
                        else UnLocalPdfReview.read { context.contentResolver.openInputStream(uri) }
                    }
                } finally { busy = false }
            }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Sprawdź pobrany blankiet PDF", style = MaterialTheme.typography.titleSmall)
            Text("Wybierz pusty formularz (do 20 MiB), bez danych osobowych. Sprawdzamy nagłówek i obliczamy SHA-256, nie weryfikujemy treści, podpisu ani pochodzenia. Nie zapisujemy kopii ani nie wysyłamy danych; dostawca pliku może korzystać z sieci.")
            OutlinedButton(enabled = !busy, onClick = {
                try { picker.launch(arrayOf("application/pdf")) }
                catch (_: Exception) { result = UnPdfResult(UnPdfStatus.READ_ERROR) }
            }) { Text("Wybierz PDF") }
            if (busy) Text("Odczyt pliku…")
            result?.let { value ->
                Text(when (value.status) {
                    UnPdfStatus.HEADER_MATCH -> "Rozpoznano nagłówek PDF — plik niezweryfikowany"
                    UnPdfStatus.INVALID_HEADER -> "Nie rozpoznano obsługiwanego nagłówka PDF."
                    UnPdfStatus.TOO_LARGE -> "Przekroczono limit 20 MiB."
                    UnPdfStatus.READ_ERROR -> "Nie można odczytać pliku."
                })
                value.sha256?.let { hash ->
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text("${value.bytes} B · SHA-256: $hash")
                    }
                    OutlinedTextField(value = expected, onValueChange = { expected = it.take(128) },
                        label = { Text("SHA-256 ze źródła (opcjonalnie)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Text(when (UnPdfChecksum.compare(value, expected)) {
                        UnPdfComparison.NO_REFERENCE -> "Nie podano sumy odniesienia."
                        UnPdfComparison.INVALID_REFERENCE -> "Wymagane 64 znaki szesnastkowe."
                        UnPdfComparison.NO_RESULT -> "Brak wyniku do porównania."
                        UnPdfComparison.MATCH -> "Sumy zgodne. Nie potwierdza to autentyczności pliku."
                        UnPdfComparison.DIFFERENT -> "Sumy różne — sprawdź źródło i wersję pliku."
                    })
                }
                TextButton(onClick = { result = null; expected = "" }) { Text("Wyczyść wynik") }
            }
        }
    }
}
