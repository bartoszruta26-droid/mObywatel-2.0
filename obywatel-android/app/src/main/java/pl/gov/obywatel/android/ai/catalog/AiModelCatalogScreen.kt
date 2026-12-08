// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.io.File

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

/**
 * The release layer supplies an authenticated catalog and coordinator together.
 * A public discovery listing is never accepted as installation authority.
 */
internal class VerifiedModelManagement(
    private val catalog: VerifiedAiModelCatalog,
    private val coordinator: ModelInstallationCoordinator,
    private val registry: FileInstalledModelRegistry,
    private val runtimeReady: (AiModelDescriptor) -> Boolean
) {
    fun available(): List<AiModelDescriptor> {
        catalog.assertCurrent()
        return catalog.list(AiModelTask.LLM).sortedBy { it.artifactSizeBytes }
    }
    fun installed(): List<InstalledModelRecord> = registry.list()
    fun install(id: String, version: String) {
        require(catalog.find(id, version)?.task == AiModelTask.LLM)
        coordinator.install(id, version)
    }
    fun installAndActivate(id: String, version: String) {
        if (installed().none { it.id == id && it.version == version }) install(id, version)
        // Keep the installed model if runtime readiness prevents activation.
        activate(id, version)
    }
    fun activate(id: String, version: String) {
        catalog.assertCurrent()
        val model = requireNotNull(catalog.find(id, version))
        require(model.task == AiModelTask.LLM && runtimeReady(model)) {
            "Brak zgodnego, gotowego silnika LLM."
        }
        coordinator.activate(id, version)
    }
}

@Composable
fun AiModelCatalogScreen(onBack: () -> Unit) = AiModelCatalogContent(null, onBack)

@Composable
internal fun AiModelCatalogScreen(management: VerifiedModelManagement, onBack: () -> Unit) =
    AiModelCatalogContent(management, onBack)

@Composable
private fun AiModelCatalogContent(management: VerifiedModelManagement?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var installed by remember { mutableStateOf<List<InstalledModelRecord>>(emptyList()) }
    var available by remember { mutableStateOf<List<AiModelDescriptor>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            val result = withContext(Dispatchers.IO) {
                val records = management?.installed() ?: FileInstalledModelRegistry(File(context.filesDir, "ai-models/installed-models.json")).list()
                records to (management?.available() ?: emptyList())
            }
            installed = result.first
            available = result.second
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            available = emptyList()
            error = failure.localizedMessage ?: "Nie można odczytać rejestru modeli."
        } finally { loading = false }
    }
    fun perform(activate: Boolean, model: AiModelDescriptor, configure: Boolean = false) {
        val service = management ?: return
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (configure) service.installAndActivate(model.id, model.version)
                    else if (activate) service.activate(model.id, model.version)
                    else service.install(model.id, model.version)
                }
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                refresh()
                error = failure.localizedMessage ?: "Nie można wykonać operacji na modelu."
            } finally { busy = false }
        }
    }
    LaunchedEffect(management) { refresh() }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Wróć") }
            Column(Modifier.weight(1f)) {
                Text("Katalog modeli AI", style = MaterialTheme.typography.headlineSmall)
                Text("Modele lokalne i zarządzanie instalacją", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("  Modele na urządzeniu", style = MaterialTheme.typography.titleMedium)
                }
                Text("Katalog rozdziela modele językowe, rozpoznawanie mowy, syntezę mowy, grafikę, animację i reprezentacje wektorowe.")
                Text("Przed udostępnieniem modelu wymagane są: zaufany podpis manifestu, zgodność licencji, kontrola integralności oraz zgodność urządzenia.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zainstalowane: ${installed.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                Text("Odśwież")
            }
        }
        if (busy) Text("Trwa pobieranie, instalacja lub konfiguracja modelu.")
        if (management == null) Text("Brak skonfigurowanego zaufanego katalogu. Instalacja i aktywacja są niedostępne.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (loading || busy) {
            CircularProgressIndicator()
        } else if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error)
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (available.isEmpty() && installed.isEmpty()) item {
                    Text("Brak zainstalowanych modeli i zweryfikowanych ofert instalacji.")
                }
                items(available, key = { "available:${it.id}:${it.version}" }) { model ->
                    val record = installed.firstOrNull { it.id == model.id && it.version == model.version }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(model.displayName, style = MaterialTheme.typography.titleMedium)
                            Text("${model.version} • ${model.licenseId} • ${model.artifactSizeBytes / 1_000_000} MB")
                            Text(if (record?.active == true) "Wybrany w rejestrze" else if (record != null) "Zainstalowany" else "Dostępny w podpisanym katalogu")
                            if (record == null) {
                                Button(onClick = { perform(false, model, configure = true) }, enabled = !busy) { Text("Pobierz, zapisz i skonfiguruj") }
                                OutlinedButton(onClick = { perform(false, model) }, enabled = !busy) { Text("Tylko pobierz i zainstaluj") }
                            }
                            else if (!record.active) Button(onClick = { perform(true, model) }, enabled = !busy) { Text("Aktywuj model") }
                        }
                    }
                }
                items(installed.filter { record -> available.none { it.id == record.id && it.version == record.version } },
                    key = { "installed:${it.id}:${it.version}" }) { model ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(model.id, style = MaterialTheme.typography.titleMedium)
                            Text("Wersja ${model.version}")
                            Text(if (model.active) "Wybrany w rejestrze — stan silnika niepotwierdzony" else "Zarejestrowany")
                            Text("Brak aktualnego dowodu katalogu dla aktywacji.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text("Pobieranie, weryfikacja podpisu i instalacja są realizowane przez warstwę usług; ekran katalogu nie wykonuje kodu dostarczonego w paczkach modeli.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
