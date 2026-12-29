// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import pl.gov.obywatel.android.ai.assistant.data.LocalReplyMetrics
import pl.gov.obywatel.android.ai.assistant.data.LocalInferenceResources
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyProfile
import pl.gov.obywatel.android.ai.assistant.domain.LlmMessage
import pl.gov.obywatel.android.ai.assistant.data.LlamaGenerationCheckResult
import pl.gov.obywatel.android.ai.assistant.data.VerifiedLlamaModelSource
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
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import pl.gov.obywatel.android.ModelCopies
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
import androidx.compose.ui.platform.testTag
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
) : InstalledModelMaintenance {
    suspend fun copyModels(context: android.content.Context, tree: android.net.Uri, restore: Boolean,
                           progress: (String) -> Unit): Int = withContext(Dispatchers.IO) {
        val dir = ModelCopies.folder(context, tree)
        val records = installed()
        var count = 0
        for (model in available()) {
            val present = records.any { it.id == model.id && it.version == model.version }
            if (restore == present) continue
            val name = "llm-${model.sha256.lowercase()}.bin"
            val job = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
            if (restore) {
                val doc = dir.findFile(name) ?: continue
                progress("Przywracanie • ${model.displayName}")
                ModelCopies.read(context, doc).use { input ->
                    val guarded = object : java.io.FilterInputStream(input) {
                        override fun read(b: ByteArray, off: Int, len: Int): Int {
                            if (job?.isCancelled == true) throw CancellationException("Przerwano kopiowanie")
                            return super.read(b, off, len)
                        }
                    }
                    coordinator.restoreFile(model, guarded)
                }
            } else {
                ModelCopies.export(context, dir, coordinator.backupFile(model), name,
                    model.artifactSizeBytes, model.sha256) { progress("${model.displayName} • $it") }
            }
            count++
        }
        count
    }

    fun available(): List<AiModelDescriptor> {
        catalog.assertCurrent()
        return catalog.list(AiModelTask.LLM).sortedBy { it.artifactSizeBytes }
    }
    override fun installed(): List<InstalledModelRecord> = registry.list()
    override fun remove(modelId: String, version: String): Boolean =
        coordinator.remove(modelId, version)
    fun install(id: String, version: String) {
        require(catalog.find(id, version)?.task == AiModelTask.LLM)
        coordinator.install(id, version)
    }
    fun installAndActivate(id: String, version: String) {
        if (installed().none { it.id == id && it.version == version }) install(id, version)
        // Keep the installed model if runtime readiness prevents activation.
        activate(id, version)
    }
    fun verifyInstalled(id: String, version: String) {
        catalog.assertCurrent()
        require(catalog.find(id, version)?.task == AiModelTask.LLM)
        coordinator.verifyInstalledForActivation(id, version)
    }
    suspend fun preflightActiveModel(): ActiveModelPreflight = coordinator.preflightActiveModel()

    suspend fun checkGeneration(id: String, version: String): LlamaGenerationCheckResult =
        coordinator.checkLocalGeneration(id, version)

    suspend fun generateLocalReply(question: String, history: List<LlmMessage> = emptyList(),
        onPreview: (String) -> Unit = {},
        onMetrics: (LocalReplyMetrics) -> Unit = {},
        preferredThreads: Int = LocalInferenceResources.DEFAULT_THREADS,
        profile: LocalReplyProfile = LocalReplyProfile.STANDARD): String? =
        coordinator.generateLocalReply(question, history, onPreview, onMetrics, preferredThreads, profile)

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
fun AiModelCatalogScreen(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val maintenance = remember(context) { FileInstalledModelMaintenance.forAppFiles(context.filesDir) }
    AiModelCatalogContent(null, maintenance, onBack)
}

@Composable
internal fun AiModelCatalogScreen(management: VerifiedModelManagement, onBack: () -> Unit) =
    AiModelCatalogContent(management, management, onBack)

@Composable
internal fun AiModelCatalogScreen(maintenance: InstalledModelMaintenance, onBack: () -> Unit) =
    AiModelCatalogContent(null, maintenance, onBack)

@Composable
private fun AiModelCatalogContent(
    management: VerifiedModelManagement?,
    maintenance: InstalledModelMaintenance,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var installed by remember { mutableStateOf<List<InstalledModelRecord>>(emptyList()) }
    var available by remember { mutableStateOf<List<AiModelDescriptor>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var installedSnapshotKnown by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var verificationMessage by remember { mutableStateOf<String?>(null) }
    var pendingRemoval by remember { mutableStateOf<InstalledModelRecord?>(null) }

    suspend fun refresh() {
        loading = true
        installedSnapshotKnown = false
        verificationMessage = null
        error = null
        try {
            installed = withContext(Dispatchers.IO) { maintenance.installed() }
            installedSnapshotKnown = true
            // Catalog revocation or unavailability must not prevent local
            // maintenance of already installed, inactive versions.
            available = emptyList()
            available = withContext(Dispatchers.IO) { management?.available() ?: emptyList() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            available = emptyList()
            error = failure.localizedMessage ?: "Nie można odczytać rejestru modeli."
        } finally { loading = false }
    }
    fun perform(activate: Boolean, model: AiModelDescriptor, configure: Boolean = false) {
        val service = management ?: return
        if (busy || loading || !installedSnapshotKnown) return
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
    fun verify(model: AiModelDescriptor) {
        val service = management ?: return
        if (busy || loading || !installedSnapshotKnown) return
        busy = true
        error = null
        verificationMessage = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { service.verifyInstalled(model.id, model.version) }
                verificationMessage = "Sprawdzono artefakt i wymagania urządzenia: " + model.displayName +
                    ". Wynik nie potwierdza załadowania modelu ani działania inferencji."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Nie potwierdzono poprawności artefaktu lub aktualnej zgodności urządzenia."
            } finally { busy = false }
        }
    }
    fun checkGeneration(model: AiModelDescriptor) {
        val service = management ?: return
        if (busy || loading || !installedSnapshotKnown) return
        if (installed.none { it.id == model.id && it.version == model.version && it.active }) return
        busy = true
        error = null
        verificationMessage = null
        scope.launch {
            try {
                val result = service.checkGeneration(model.id, model.version)
                verificationMessage = when (result) {
                    LlamaGenerationCheckResult.GENERATED_TEXT -> "Lokalna próba generowania tekstu zakończona pomyślnie. Nie potwierdza połączenia MCP."
                    LlamaGenerationCheckResult.NO_RESULT -> "Model nie wygenerował tekstu w próbie lokalnej."
                    LlamaGenerationCheckResult.TIMED_OUT -> "Przekroczono czas próby lokalnej."
                    LlamaGenerationCheckResult.FAILED -> "Nie potwierdzono lokalnego generowania tekstu."
                    LlamaGenerationCheckResult.BUSY -> "Inne lokalne generowanie jest w toku. Ponów próbę po jego zakończeniu."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Nie udało się wykonać lokalnej próby."
            } finally { busy = false }
        }
    }

    fun remove(record: InstalledModelRecord) {
        if (busy || loading || !installedSnapshotKnown) return
        pendingRemoval = null
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { maintenance.remove(record.id, record.version) }
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                refresh()
                // An unsuccessful removal can indicate that the previously
                // displayed model state is stale. Require a deliberate refresh
                // before allowing another mutation, even if the list was read.
                installedSnapshotKnown = false
                error = failure.localizedMessage ?: "Nie można usunąć modelu."
            } finally { busy = false }
        }
    }
    val copyContext = LocalContext.current
    var restoreModels by rememberSaveable { mutableStateOf(false) }
    var transfer by remember { mutableStateOf("") }
    val modelFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (management != null && tree != null && !busy) {
            val restore = restoreModels
            busy = true
            transfer = "Sprawdzanie modeli…"
            scope.launch {
                try {
                    val count = management.copyModels(copyContext, tree, restore) { transfer = it }
                    transfer = when {
                        count == 0 -> "Brak pasujących modeli do skopiowania"
                        restore -> "Przywrócono modele: $count. Wybierz model do aktywacji."
                        else -> "Sprawdzono kopie modeli: $count"
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { transfer = "Przerwano kopiowanie • " + e.message.orEmpty().take(180) }
                finally { busy = false }
                refresh()
            }
        }
    }
    LaunchedEffect(management, maintenance) { refresh() }

    pendingRemoval?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            modifier = Modifier.testTag("model-remove-dialog"),
            title = { Text("Usunąć tę wersję modelu?") },
            text = { Text("${record.id} • ${record.version}\nUsunięty zostanie plik tej wersji i jej wpis na liście instalacji.") },
            confirmButton = {
                TextButton(onClick = { remove(record) }, enabled = !busy,
                    modifier = Modifier.testTag("model-remove-confirm")) { Text("Usuń") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null },
                    modifier = Modifier.testTag("model-remove-cancel")) { Text("Anuluj") }
            }
        )
    }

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
                Text("Usuń nieużywane wersje, aby zwolnić miejsce. Nowe modele instaluj ze zweryfikowanego katalogu.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zainstalowane: ${installed.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { scope.launch { refresh() } }, enabled = !loading && !busy) {
                Text("Odśwież")
            }
        }
        if (transfer.isNotEmpty()) Text(transfer)
        if (busy) Text("Trwa operacja na modelu.")
        if (management == null) Text("Brak skonfigurowanego zaufanego katalogu. Możesz przeglądać instalacje i usuwać nieaktywne wersje.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        verificationMessage?.let { Text(it, modifier = Modifier.testTag("model-verification-status"), style = MaterialTheme.typography.bodySmall) }
        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("model-operation-error"))
        }
        if (loading || busy) {
            CircularProgressIndicator()
        } else {
            LazyColumn(Modifier.weight(1f).testTag("model-catalog-list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (management != null && installedSnapshotKnown && available.isNotEmpty()) item {
                    Column {
                        Text("Kopia LLM • wybierz lokalny folder Dokumenty/Modele AI. Po reinstalacji wskaż ten sam folder. Pozostań na ekranie do zakończenia.")
                        OutlinedButton(onClick = { restoreModels = false; modelFolder.launch(null) }) { Text("Zapisz modele LLM w folderze") }
                        OutlinedButton(onClick = { restoreModels = true; modelFolder.launch(null) }) { Text("Przywróć modele LLM z folderu") }
                    }
                }
                if (!installedSnapshotKnown) item {
                    Text("Nie potwierdzono aktualnej listy instalacji. Odśwież rejestr przed wykonaniem operacji.")
                }
                if (available.isEmpty() && installed.isEmpty() && installedSnapshotKnown) item {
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
                                Button(onClick = { perform(false, model, configure = true) }, enabled = !busy && installedSnapshotKnown) { Text("Pobierz, zapisz i skonfiguruj") }
                                OutlinedButton(onClick = { perform(false, model) }, enabled = !busy && installedSnapshotKnown) { Text("Tylko pobierz i zainstaluj") }
                            }
                            else if (!record.active) Button(onClick = { perform(true, model) }, enabled = !busy && installedSnapshotKnown) { Text("Aktywuj model") }
                            if (record != null) {
                                OutlinedButton(onClick = { verify(model) }, enabled = !busy && installedSnapshotKnown,
                                    modifier = Modifier.testTag("model-verify:${record.id}:${record.version}")) { Text("Sprawdź plik modelu") }
                                if (record.active && model.runtimeId == VerifiedLlamaModelSource.RUNTIME_ID &&
                                    model.artifactFormat.equals("GGUF", ignoreCase = true)) {
                                    OutlinedButton(onClick = { checkGeneration(model) }, enabled = !busy && installedSnapshotKnown,
                                        modifier = Modifier.testTag("model-generate-check:${record.id}:${record.version}")) { Text("Sprawdź generowanie lokalne") }
                                }
                                RemoveModelButton(record, enabled = !busy && installedSnapshotKnown) { pendingRemoval = record }
                            }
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
                            RemoveModelButton(model, enabled = !busy && installedSnapshotKnown) { pendingRemoval = model }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text("Aktywnej wersji nie można usunąć. Wybierz wcześniej inną wersję modelu.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RemoveModelButton(record: InstalledModelRecord, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !record.active,
        modifier = Modifier.testTag("model-remove:${record.id}:${record.version}")
    ) { Text("Usuń wersję") }
}

