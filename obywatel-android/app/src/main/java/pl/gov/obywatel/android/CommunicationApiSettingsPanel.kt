// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Local configuration with separately confirmed, supported service checks. */
@Composable
internal fun CommunicationApiSettingsPanel(
    service: CommunicationApiService,
    store: CommunicationApiCredentialStore = CommunicationApiCredentialStore.device
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val work = backgroundTasks()
    var endpoint by remember(service) { mutableStateOf("") }
    // Never use rememberSaveable for credential input.
    var secret by remember(service) { mutableStateOf("") }
    var savedEndpoint by remember(service) { mutableStateOf<String?>(null) }
    var ready by remember(service) { mutableStateOf(false) }
    var busy by remember(service) { mutableStateOf(false) }
    var status by remember(service) { mutableStateOf("") }
    var confirmDelete by remember(service) { mutableStateOf(false) }
    var confirmProbe by remember(service) { mutableStateOf(false) }
    val tag = "api-credential-${service.name}"
    val allowsEditing = service != CommunicationApiService.AI
    LaunchedEffect(service, store, context) {
        try {
            savedEndpoint = withContext(Dispatchers.IO) { store.savedEndpoint(context, service) }
            endpoint = savedEndpoint.orEmpty()
            ready = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            status = "Nie można odczytać zaszyfrowanej konfiguracji."
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Konfiguracja API: ${service.name}", style = MaterialTheme.typography.titleMedium)
        Text("Zapis lokalny jest niezależny od testu HTTPS i nie potwierdza logowania.")
        when (service) {
            CommunicationApiService.AI -> Text("Konfiguracja starszego typu, tylko podgląd adresu i usunięcie zapisu. Klucz dostawcy AI powinien pozostać na zaufanym serwerze.")
            CommunicationApiService.AI_GATEWAY -> Text("Podaj adres własnego zaufanego serwera pośredniczącego oraz wydany dla aplikacji token dostępu. Nie podawaj klucza dostawcy AI. Obecnie dostępny jest wyłącznie zapis lokalny.")
            CommunicationApiService.MOODLE -> Text("Test API obsługuje adres zakończony /webservice/rest/server.php.")
            CommunicationApiService.JOOMLA -> Text("Test API obsługuje adres zakończony /api/index.php/v1/content/articles.")
        }
        Text(if (savedEndpoint != null) "Zapisano dane tej usługi." else "Brak zapisanych danych tej usługi.")
        OutlinedTextField(endpoint, { endpoint = it }, label = { Text("Adres HTTPS API") },
            modifier = Modifier.fillMaxWidth().testTag("$tag-endpoint"), singleLine = true,
            enabled = ready && !busy && allowsEditing, isError = endpoint.length > 2048)
        if (allowsEditing) CommunicationPasswordField(secret, { secret = it },
            when (service.kind) {
                CommunicationCredentialKind.API_KEY -> "Klucz API"
                CommunicationCredentialKind.OAUTH_ACCESS_TOKEN -> "Token dostępu do serwera"
                else -> "Token API"
            },
            modifier = Modifier.fillMaxWidth().testTag("$tag-secret"),
            enabled = ready && !busy, maxLength = 8192)
        if (allowsEditing) Button(enabled = ready && !busy && endpoint.isNotBlank() && endpoint.length <= 2048 &&
            secret.isNotEmpty() && secret.length <= 8192,
            modifier = Modifier.fillMaxWidth().testTag("$tag-save"), onClick = {
                if (busy || !allowsEditing) return@Button
                val entered = secret
                val address = endpoint
                busy = true
                scope.launch {
                    try {
                        savedEndpoint = withContext(Dispatchers.IO) {
                            val profile = CommunicationApiProfile(service, address, entered)
                            store.save(context, profile)
                            profile.endpoint
                        }
                        endpoint = savedEndpoint.orEmpty()
                        secret = ""
                        work.catalogs.remove(service.name)?.job?.cancel()
                        status = "Zapisano i sprawdzono integralność lokalnej konfiguracji."
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        status = "Nie potwierdzono zapisu. Sprawdź adres HTTPS i format tokenu."
                    } finally {
                        busy = false
                    }
                }
            }) { Text("Zapisz lokalnie") }
        if (service == CommunicationApiService.MOODLE || service == CommunicationApiService.JOOMLA) {
            OutlinedButton(enabled = ready && !busy && canCheckSavedCommunicationApi(service, savedEndpoint, endpoint, secret.isNotEmpty()),
                modifier = Modifier.fillMaxWidth().testTag("$tag-probe"),
                onClick = { confirmProbe = true }) { Text("Sprawdź zapisany token w API") }
            savedEndpoint?.let { saved ->
                CatalogSyncPanel(service, store, saved, ready && !busy &&
                    canCheckSavedCommunicationApi(service, saved, endpoint, secret.isNotEmpty()))
            }
        }
        OutlinedButton(enabled = ready && !busy && savedEndpoint != null,
            modifier = Modifier.fillMaxWidth().testTag("$tag-delete"),
            onClick = { confirmDelete = true }) { Text("Usuń zapisane dane") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        CommunicationApiOperationStatus(status)
    }
    if (confirmProbe) AlertDialog(
        onDismissRequest = { confirmProbe = false },
        title = { Text("Sprawdzić dostęp do API?") },
        text = { Text("Jedno żądanie tylko do zapisanego adresu HTTPS, z zapisanym tokenem. Użyj wyłącznie własnej lub uprawnionej usługi. Bez ponawiania i przekierowań.") },
        confirmButton = {
            TextButton(onClick = {
                confirmProbe = false
                val address = savedEndpoint
                if (!busy && address != null && canCheckSavedCommunicationApi(service, address, endpoint, secret.isNotEmpty())) {
                    busy = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) {
                                checkSavedCommunicationApi(context, service, address, store)
                            }
                            status = result.userMessage()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            status = "Nie potwierdzono odpowiedzi API. Sprawdź rejestr."
                        } finally {
                            busy = false
                        }
                    }
                }
            }) { Text("Sprawdź") }
        },
        dismissButton = { TextButton(onClick = { confirmProbe = false }) { Text("Anuluj") } }
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Usunąć konfigurację ${service.name}?") },
        text = { Text("Usuwa wyłącznie lokalny zapis. Nie unieważnia tokenu u dostawcy.") },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                if (!busy) {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { store.clear(context, service) }
                            work.catalogs.remove(service.name)?.job?.cancel()
                            savedEndpoint = null
                            endpoint = ""
                            secret = ""
                            status = "Usunięto lokalną konfigurację."
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            status = "Nie udało się potwierdzić usunięcia konfiguracji."
                        } finally {
                            busy = false
                        }
                    }
                }
            }) { Text("Usuń") }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Anuluj") } }
    )
}

@Composable
internal fun CommunicationApiOperationStatus(status: String) {
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
