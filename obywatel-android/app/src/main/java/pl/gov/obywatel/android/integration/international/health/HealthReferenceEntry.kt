// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class HealthSelection { FHIR, REFERENCE, WHO_ENTITY }

@Composable
internal fun HealthReferenceEntry(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var review by remember { mutableStateOf<FhirLocalReviewResult?>(null) }
    var reference by remember { mutableStateOf<HealthClassificationReference?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var whoEntityId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val accept: (android.net.Uri?, HealthSelection) -> Unit = { uri, selection ->
        val classification = selection != HealthSelection.FHIR
        if (uri != null && !busy) {
            if (classification) { reference = null; whoEntityId = null } else review = null
            message = null
            busy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        if (uri.scheme != "content") HealthFileResult(HealthFileStatus.READ_ERROR)
                        else try {
                            val open = { context.contentResolver.openInputStream(uri) }
                            when (selection) {
                                HealthSelection.REFERENCE -> HealthFileImport.readClassification(open)
                                HealthSelection.WHO_ENTITY -> HealthFileImport.readWhoEntity(open)
                                HealthSelection.FHIR -> HealthFileImport.reviewFhir(open)
                            }
                        } catch (_: IllegalArgumentException) {
                            HealthFileResult(HealthFileStatus.READ_ERROR)
                        }
                    }
                    if (classification) { reference = result.reference; whoEntityId = result.whoEntityId } else review = result.review
                    message = when (result.status) {
                        HealthFileStatus.AVAILABLE -> "Podgląd wybranego pliku. Dane nie są zapisywane w archiwum."
                        HealthFileStatus.TOO_LARGE -> "Plik przekracza limit podglądu."
                        HealthFileStatus.INVALID_DATA -> "Nieobsługiwane lub nieprawidłowe dane."
                        HealthFileStatus.READ_ERROR -> "Nie można odczytać wybranego pliku."
                    }
                } finally { busy = false }
            }
        }
    }
    val fhirPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { accept(it, HealthSelection.FHIR) }
    val classificationPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { accept(it, HealthSelection.REFERENCE) }
    val whoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { accept(it, HealthSelection.WHO_ENTITY) }
    val mimeTypes = arrayOf("application/json", "application/fhir+json", "text/plain", "application/octet-stream")
    HealthReferencePanel(review = review, reference = reference, onSelectLocalFile = {
        try { fhirPicker.launch(mimeTypes) } catch (_: Exception) { message = "Wybór dokumentu niedostępny." }
    }, onOpenExternal = { url ->
        try { uriHandler.openUri(url) } catch (_: Exception) { message = "Nie można otworzyć przeglądarki." }
    }, onBack = onBack, onSelectClassificationFile = {
        try { classificationPicker.launch(mimeTypes) } catch (_: Exception) { message = "Wybór dokumentu niedostępny." }
    }, onClear = {
        review = null
        reference = null
        whoEntityId = null
        message = null
    }, busy = busy, statusMessage = message, whoEntityId = whoEntityId, onSelectWhoFile = {
        try { whoPicker.launch(arrayOf("application/json", "application/ld+json", "text/plain", "application/octet-stream")) } catch (_: Exception) { message = "Wybór dokumentu niedostępny." }
    })
}
