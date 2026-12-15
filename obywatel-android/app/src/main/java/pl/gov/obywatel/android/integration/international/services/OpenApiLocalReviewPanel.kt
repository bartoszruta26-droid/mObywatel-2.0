// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import android.net.Uri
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
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

@Composable
internal fun OpenApiLocalReviewPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<OpenApiPreviewResult?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && !busy) {
            busy = true
            result = null
            message = null
            scope.launch {
                try {
                    result = withContext(Dispatchers.IO) {
                        if (uri.scheme != "content") return@withContext null
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val buffer = ByteArray(4096)
                            val out = ByteArrayOutputStream()
                            val limit = 250_000
                            while (true) {
                                val size = input.read(buffer, 0, minOf(buffer.size, limit + 1 - out.size()))
                                if (size < 0) break
                                if (size == 0) throw IOException("Empty read")
                                out.write(buffer, 0, size)
                                if (out.size() > limit) return@use OpenApiPreviewResult(OpenApiPreviewStatus.TOO_LARGE)
                            }
                            val raw = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                                .onUnmappableCharacter(CodingErrorAction.REPORT)
                                .decode(ByteBuffer.wrap(out.toByteArray())).toString().removePrefix("\uFEFF")
                            OpenApiContractPreview.inspect(raw)
                        }
                    }
                    if (result == null) message = "Nie można odczytać dokumentu."
                } catch (_: IOException) {
                    message = "Nie można odczytać dokumentu JSON w UTF-8."
                } catch (_: SecurityException) {
                    message = "Brak dostępu do dokumentu."
                } catch (_: IllegalArgumentException) {
                    message = "Nieprawidłowy dokument."
                } finally { busy = false }
            }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Podgląd kontraktu OpenAPI", style = MaterialTheme.typography.titleMedium)
            Text("Wybierz publiczną specyfikację JSON 3.0/3.1, np. GovStack. To podgląd struktury, nie pełna walidacja ani wywołanie usługi. Nie wybieraj dokumentów zawierających sekrety.")
            OutlinedButton(enabled = !busy, onClick = {
                try { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                catch (_: Exception) { message = "Wybór dokumentu niedostępny." }
            }) { Text("Wybierz specyfikację") }
            if (busy) Text("Odczytywanie…")
            message?.let { Text(it) }
            result?.let { preview ->
                Text(when (preview.status) {
                    OpenApiPreviewStatus.AVAILABLE -> "Podgląd struktury"
                    OpenApiPreviewStatus.TOO_LARGE -> "Przekroczony limit podglądu"
                    OpenApiPreviewStatus.UNSUPPORTED_VERSION -> "Nieobsługiwana wersja OpenAPI"
                    OpenApiPreviewStatus.INVALID_STRUCTURE -> "Nieprawidłowa lub nieobsługiwana struktura"
                })
                preview.summary?.let {
                    Text(it.title)
                    Text("OpenAPI ${it.version} · dokument ${it.documentVersion}")
                    Text("Ścieżki: ${it.pathCount} · zadeklarowane operacje: ${it.operationCount}")
                    Text("Źródło dokumentu nie zostało uwierzytelnione.")
                }
                TextButton(onClick = { result = null; message = null }) { Text("Wyczyść podgląd") }
            }
        }
    }
}
