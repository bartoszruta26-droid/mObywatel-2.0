// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.filled.Description
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.gov.obywatel.android.ai.assistant.data.LlamaBackendCheck
import pl.gov.obywatel.android.ai.assistant.data.LocalInferenceResources
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyProfile
import pl.gov.obywatel.android.ai.assistant.data.LlamaLocalReply
import pl.gov.obywatel.android.ai.assistant.data.ReplyContinuation
import pl.gov.obywatel.android.ai.assistant.data.LlamaBackendCheckResult
import pl.gov.obywatel.android.ai.catalog.AiModelCatalogScreen
import pl.gov.obywatel.android.ai.catalog.ActiveModelPreflight
import pl.gov.obywatel.android.ai.catalog.InstalledModelMaintenance
import pl.gov.obywatel.android.ai.catalog.VerifiedModelManagement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class AssistantWorkMode(val label: String, val local: Boolean, val autoPilot: Boolean) {
    LLM_ONLY("Tylko LLM", true, false),
    LLM_AUTOPILOT("LLM + AutoPilot ChatGPT", true, true),
    AUTOPILOT_ONLY("Tylko AutoPilot ChatGPT", false, true);
    companion object {
        fun fromStored(value: String?): AssistantWorkMode = entries.firstOrNull { it.name == value } ?: LLM_ONLY
    }
}

internal data class PublicQwenVariant(val family: String, val filename: String, val quantization: String, val approxMb: Int,
    val sourceRevision: String = "main", val owner: String = "Qwen") {
    val id: String get() = "$family/$filename"
    val source: String get() = "https://huggingface.co/$owner/$family/blob/$sourceRevision/$filename"
    val download: String get() = "https://huggingface.co/$owner/$family/resolve/$sourceRevision/$filename?download=true"
}

// Discovery only: these public links are not signed installation descriptors.
internal val publicQwenVariants get() = ModelJson.data.links

internal object AssistantPreferences {
    private fun prefs(context: Context) = context.getSharedPreferences("assistant_settings_v1", Context.MODE_PRIVATE)
    private fun storedString(context: Context, key: String): String? =
        try { prefs(context).getString(key, null) }
        catch (_: ClassCastException) { null }

    fun mode(context: Context) = AssistantWorkMode.fromStored(storedString(context, "mode"))
    fun setMode(context: Context, mode: AssistantWorkMode) {
        check(prefs(context).edit().putString("mode", mode.name).commit())
    }
    fun preferredModel(context: Context): String? =
        QwenMcpAgentProfile.preferredModel(
            storedString(context, "preferred_model"),
            ModelJson.load(context).links.map { it.id }
        )
    fun inferenceThreads(context: Context): Int = LocalInferenceResources.threads(
        try { prefs(context).getInt("inference_threads", LocalInferenceResources.DEFAULT_THREADS) }
        catch (_: ClassCastException) { LocalInferenceResources.DEFAULT_THREADS }
    )

    fun effectiveInferenceThreads(context: Context): Int {
        val saving = try {
            (context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)?.isPowerSaveMode
        } catch (_: SecurityException) { null }
        // Unknown power state retains the conservative battery-saving cap.
        return LocalInferenceResources.effectiveThreads(inferenceThreads(context),
            Runtime.getRuntime().availableProcessors(), saving != false)
    }

    fun setInferenceThreads(context: Context, threads: Int) {
        require(threads == LocalInferenceResources.threads(threads))
        check(prefs(context).edit().putInt("inference_threads", threads).commit())
    }

    fun replyProfile(context: Context): LocalReplyProfile = LocalReplyProfile.fromStored(
        storedString(context, "reply_profile")
    )

    fun reviewPasses(context: Context) = (prefs(context).all["review_passes"] as? Int ?: 1).coerceIn(1, 32)
    fun setReviewPasses(context: Context, passes: Int) {
        prefs(context).edit().putInt("review_passes", passes.coerceIn(1, 32)).apply()
    }

    fun setReplyProfile(context: Context, profile: LocalReplyProfile) {
        check(prefs(context).edit().putString("reply_profile", profile.name).commit())
    }

    fun setPreferredModel(context: Context, id: String) {
        require(ModelJson.load(context).links.any { it.id == id })
        check(prefs(context).edit().putString("preferred_model", id).commit())
    }
}

@Composable
internal fun AiSettingsScreen(
    onBack: () -> Unit,
    management: VerifiedModelManagement? = null,
    maintenance: InstalledModelMaintenance? = null
) {
    val context = LocalContext.current
    var catalog by remember { mutableStateOf(ModelJson.load(context)) }
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var operationModelId by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(AssistantPreferences.mode(context)) }
    var selected by remember { mutableStateOf(AssistantPreferences.preferredModel(context)) }
    var showInstalled by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var lightweightOnly by remember { mutableStateOf(false) }
    var checkingBackend by remember { mutableStateOf(false) }
    var checkingArtifact by remember { mutableStateOf(false) }
    var artifactResult by remember { mutableStateOf<ActiveModelPreflight?>(null) }
    var inferenceThreads by remember { mutableStateOf(AssistantPreferences.inferenceThreads(context)) }
    var savingThreads by remember { mutableStateOf(false) }
    var replyProfile by remember { mutableStateOf(AssistantPreferences.replyProfile(context)) }
    var savingProfile by remember { mutableStateOf(false) }
    var backendResult by remember { mutableStateOf<LlamaBackendCheckResult?>(null) }
    if (showHistory) {
        androidx.activity.compose.BackHandler { showHistory = false }
        AssistantConversationScreen(onBack = { showHistory = false }, settingsMode = true, management = management)
        return
    }
    if (showInstalled) {
        androidx.activity.compose.BackHandler { showInstalled = false }
        when {
            management != null -> AiModelCatalogScreen(management, onBack = { showInstalled = false })
            maintenance != null -> AiModelCatalogScreen(maintenance, onBack = { showInstalled = false })
            else -> AiModelCatalogScreen(onBack = { showInstalled = false })
        }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("‹  Powrót do ustawień", color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text("Ustawienia AI", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        CollapsibleGraphicSettingsSection("Rozmowy i historia") {
            ProfileActionCard("Historia rozmów, projekty i rozmowa domyślna", "Utwórz, otwórz lub wybierz rozmowę domyślną", androidx.compose.material.icons.Icons.Filled.Description) { showHistory = true }
        }
        CollapsibleGraphicSettingsSection("Tryb pracy") { Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tryb pracy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                AssistantWorkMode.entries.forEach { option ->
                    Row(Modifier.fillMaxWidth().clickable {
                        runCatching { AssistantPreferences.setMode(context, option) }
                            .onSuccess { mode = option }.onFailure { message = "Nie zapisano trybu pracy." }
                    }.testTag("ai-mode-${option.name}"), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = mode == option, onClick = null)
                        Text(option.label)
                    }
                }
                Text("Tryb zapisuje preferencję. Lokalny LLM wymaga zweryfikowanego aktywnego modelu; bezpośredni transport AutoPilot nie jest potwierdzony.",
                    style = MaterialTheme.typography.bodySmall)
            }
        } }
        CollapsibleGraphicSettingsSection("Agent Qwen i MCP") {
            Text("Domyślny profil: ${QwenMcpAgentProfile.DEFAULT_MODEL_ID}", style = MaterialTheme.typography.bodySmall)
            Text("Preferowany wariant: ${selected ?: "Brak"}", style = MaterialTheme.typography.bodySmall)
            Text("Stan agenta: szkielet lokalny", modifier = Modifier.testTag("qwen-agent-state"))
            OutlinedButton(enabled = !checkingBackend && !checkingArtifact, onClick = {
                checkingBackend = true
                backendResult = null
                scope.launch {
                    try {
                        backendResult = LlamaBackendCheck.checkAdmitted()
                    } finally { checkingBackend = false }
                }
            }, modifier = Modifier.testTag("llama-backend-check")) { Text("Sprawdź lokalny silnik JNI") }
            if (checkingBackend) Text("Sprawdzanie biblioteki natywnej…")
            backendResult?.let { result ->
                Text(when (result) {
                    LlamaBackendCheckResult.SESSION_CREATED_AND_CLOSED -> "Sesja JNI utworzona i zwolniona. Nie ładowano modelu."
                    LlamaBackendCheckResult.LIBRARY_UNAVAILABLE -> "Biblioteka JNI niedostępna na urządzeniu."
                    LlamaBackendCheckResult.RESOURCE_EXHAUSTED -> "Brak zasobów do kontroli JNI."
                    LlamaBackendCheckResult.CHECK_FAILED -> "Nie potwierdzono poprawnej sesji JNI."
                    LlamaBackendCheckResult.BUSY -> "Inna lokalna operacja modelu jest w toku."
                }, modifier = Modifier.testTag("llama-backend-check-result"), style = MaterialTheme.typography.bodySmall)
            }

            if (management == null) {
                Text("Brak skonfigurowanego zaufanego katalogu instalacyjnego.", style = MaterialTheme.typography.bodySmall)
            } else {
                OutlinedButton(enabled = !checkingArtifact && !checkingBackend, onClick = {
                    checkingArtifact = true
                    artifactResult = null
                    scope.launch {
                        try { artifactResult = management.preflightActiveModel() }
                        finally { checkingArtifact = false }
                    }
                }, modifier = Modifier.testTag("llm-active-artifact-check")) { Text("Sprawdź aktywny plik modelu") }
                if (checkingArtifact) Text("Weryfikacja aktywnego modelu…")
                artifactResult?.let { result ->
                    Text(when (result) {
                        ActiveModelPreflight.VERIFIED_ARTIFACT -> "Plik aktywnego modelu zweryfikowany. Nie uruchomiono inferencji."
                        ActiveModelPreflight.NO_ACTIVE_MODEL -> "Brak jednoznacznie aktywnego modelu LLM."
                        ActiveModelPreflight.MODEL_UNAVAILABLE -> "Model lub dowód pochodzenia jest niedostępny albo nieaktualny."
                        ActiveModelPreflight.DEVICE_INCOMPATIBLE -> "Urządzenie nie spełnia wymagań modelu (RAM lub ABI)."
                        ActiveModelPreflight.BUSY -> "Inna operacja modelu jest w toku."
                        ActiveModelPreflight.FAILED -> "Nie udało się zweryfikować pliku modelu."
                    }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("llm-active-artifact-result"))
                }
            }

            Text("Inferencja lokalna wymaga aktywnego modelu i działającego silnika JNI. Wybór modelu nie potwierdza generowania odpowiedzi.",
                style = MaterialTheme.typography.bodySmall)
            Text("Funkcje MCP: ${QwenMcpAgentProfile.metadataTools.joinToString()}. Obsługa metadanych nie wymaga uruchomienia modelu.",
                style = MaterialTheme.typography.bodySmall)
            Text("Połączenie z ChatGPT, AutoPilot i Julia nie jest potwierdzone.", style = MaterialTheme.typography.bodySmall)
        }
        CollapsibleGraphicSettingsSection("Wydajność lokalnego LLM") {
            PadSettings(context, replyProfile)
            Text("Wątki CPU: $inferenceThreads", style = MaterialTheme.typography.titleMedium)
            Text("Oszczędzanie energii ogranicza nowe odpowiedzi do maksymalnie 2 wątków bez zmiany zapisanej preferencji.",
                style = MaterialTheme.typography.bodySmall)
            val maximum = LocalInferenceResources.maximum(Runtime.getRuntime().availableProcessors())
            (1..maximum).forEach { count ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = inferenceThreads == count, enabled = !savingThreads,
                        onClick = {
                            savingThreads = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { AssistantPreferences.setInferenceThreads(context, count) }
                                    inferenceThreads = count
                                } catch (cancelled: CancellationException) { throw cancelled }
                                catch (_: Exception) { message = "Nie zapisano liczby wątków CPU." }
                                finally { savingThreads = false }
                            }
                        }, modifier = Modifier.testTag("llm-threads:$count"))
                    Text("$count")
                }
            }
            HorizontalDivider()
            Text("Profil generowania", style = MaterialTheme.typography.titleMedium)
            var profilesOpen by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(enabled = !savingProfile, onClick = { profilesOpen = true },
                    modifier = Modifier.fillMaxWidth().testTag("llm-profile-menu")) {
                    Text("${replyProfile.label}  ·  ${replyProfile.contextTokens} / ${replyProfile.outputTokens}  ▾")
                }
                DropdownMenu(expanded = profilesOpen, onDismissRequest = { profilesOpen = false }) {
                    LocalReplyProfile.entries.forEach { option ->
                        DropdownMenuItem(text = { Text("${option.label}  ·  ${option.contextTokens} / ${option.outputTokens}") },
                            modifier = Modifier.testTag("llm-reply-profile:${option.name}"), onClick = {
                                profilesOpen = false
                                savingProfile = true
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) { AssistantPreferences.setReplyProfile(context, option) }
                                        replyProfile = option
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (_: Exception) { message = "Nie zapisano profilu generowania." }
                                    finally { savingProfile = false }
                                }
                            })
                    }
                }
            }
            Text("Tokeny kontekstu / odpowiedzi. Pamięć i model mogą ograniczyć kontekst. Przy błędzie wybierz mniejszy profil.")
            var passes by remember { mutableIntStateOf(AssistantPreferences.reviewPasses(context)) }
            val localPrefs = remember(context) { context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE) }
            var thinking by remember { mutableStateOf(localPrefs.getBoolean("native_thinking", true)) }
            var longReply by remember { mutableStateOf(localPrefs.getBoolean("long_qwen", true)) }
            var selectedOutput by remember { mutableIntStateOf(localPrefs.getInt("qwen_max_output", 0)
                .takeIf { it in LlamaLocalReply.outputChoices } ?: 0) }
            var outputMenu by remember { mutableStateOf(false) }
            fun outputLabel(value: Int) = when (value) {
                -1 -> "Zgodnie z profilem"
                0 -> "Automatycznie • długie odpowiedzi"
                else -> "$value tokenów"
            }
            Text("Limit generowania • Qwen3 i Qwen3.8 Distill (GGUF)")
            Box {
                OutlinedButton(onClick = { outputMenu = true },
                    modifier = Modifier.fillMaxWidth().testTag("qwen-output-menu")) {
                    Text(outputLabel(if (longReply) selectedOutput else -1) + "  ▾")
                }
                DropdownMenu(expanded = outputMenu, onDismissRequest = { outputMenu = false }) {
                    (listOf(-1, 0) + LlamaLocalReply.outputChoices).forEach { value ->
                        DropdownMenuItem(text = { Text(outputLabel(value)) },
                            modifier = Modifier.testTag("qwen-output-$value"), onClick = {
                                longReply = value != -1
                                selectedOutput = value.coerceAtLeast(0)
                                localPrefs.edit().putBoolean("long_qwen", longReply)
                                    .putInt("qwen_max_output", selectedOutput).apply()
                                outputMenu = false
                            })
                    }
                }
            }
            val ceiling = if (longReply && replyProfile == LocalReplyProfile.STANDARD) LocalReplyProfile.MAIL else replyProfile
            val output = LlamaLocalReply.outputBudget(ceiling, longReply, selectedOutput)
            Text("Do $output tokenów na analizę i wynik. Historia i pytanie zajmują część kontekstu. Pamięć i temperatura mogą obniżyć limit.")
            if (longReply && selectedOutput >= ceiling.contextTokens)
                Text("Wybrany limit przekracza wolny kontekst. Wybierz większy profil generowania.")
            if (longReply && replyProfile == LocalReplyProfile.STANDARD)
                Text("Przy wystarczającej pamięci profil standardowy rozszerzy kontekst do 4096 tokenów.")
            Text("Thinking • rozumowanie Qwen3 i Qwen3.8 Distill (GGUF)")
            Switch(checked = thinking, onCheckedChange = {
                localPrefs.edit().putBoolean("native_thinking", it).apply()
                thinking = it
            })
            Text("Model może zakończyć analizę wcześniej. Na analizę przypada do połowy limitu odpowiedzi. Pozostałe tokeny są dostępne na odpowiedź.")
            var resumes by remember { mutableIntStateOf(localPrefs.getInt("generation_resumes", ReplyContinuation.DEFAULT)
                .coerceIn(0, ReplyContinuation.MAX)) }
            var resumeMenu by remember { mutableStateOf(false) }
            Text("Automatyczne wznowienia po wyczerpaniu limitu tokenów")
            Box {
                OutlinedButton(onClick = { resumeMenu = true },
                    modifier = Modifier.fillMaxWidth().testTag("llm-resume-menu")) {
                    Text(if (resumes == 0) "Wyłączone  ▾" else "Maksymalnie $resumes  ▾")
                }
                DropdownMenu(expanded = resumeMenu, onDismissRequest = { resumeMenu = false }) {
                    (0..ReplyContinuation.MAX).forEach { count ->
                        DropdownMenuItem(text = { Text(if (count == 0) "Wyłączone" else "$count") },
                            modifier = Modifier.testTag("llm-resume-$count"), onClick = {
                                localPrefs.edit().putInt("generation_resumes", count).apply()
                                resumes = count
                                resumeMenu = false
                            })
                    }
                }
            }
            Text("Każde wznowienie dostaje nowy limit. Aplikacja łączy fragmenty i zatrzymuje się po wykryciu powtórki. Limit wznowień dotyczy każdego przebiegu, także korekt.")
            Text("Liczba przebiegów z korektą: $passes")
            Slider(value = passes.toFloat(), valueRange = 1f..32f, steps = 30,
                onValueChange = { passes = (it + 0.5f).toInt().coerceIn(1, 32) },
                onValueChangeFinished = { AssistantPreferences.setReviewPasses(context, passes) })
            Text("1 = jedna odpowiedź. Każdy kolejny przebieg prosi model o korektę. Więcej przebiegów wydłuża czas i zwiększa zużycie baterii.")
            Text("Zmiana dotyczy następnego lokalnego generowania. Nie oznacza potwierdzonego pomiaru temperatury ani pamięci RAM.",
                style = MaterialTheme.typography.bodySmall)
        }
        CollapsibleGraphicSettingsSection("Instalacja i aktywacja modeli") {
            CatalogControls(context) {
                catalog = ModelJson.load(context)
                selected = AssistantPreferences.preferredModel(context)
            }
            key(catalog) { QwenDownloads(context) }
            ProfileActionCard("Zainstalowane modele AI", "Rejestr i zweryfikowany katalog instalacji",
                androidx.compose.material.icons.Icons.Filled.Description) { showInstalled = true }
        }
        CollapsibleGraphicSettingsSection("Zewnętrzne AI — zaufany serwer") {
            CommunicationApiSettingsPanel(CommunicationApiService.AI_GATEWAY)
        }
        CollapsibleGraphicSettingsSection("Zewnętrzne AI — starsza konfiguracja klucza") {
            CommunicationApiSettingsPanel(CommunicationApiService.AI)
        }
        CollapsibleGraphicSettingsSection("Wyszukiwanie modeli") { TabletModelDiscoveryPanel() }
        HorizontalDivider()
        CollapsibleGraphicSettingsSection("Modele Qwen • GGUF") {
        Text("Linki Qwen i Unsloth według szacowanej jakości PL lub EN. Sprawdź licencję u wydawcy. Rozmiary plików są przybliżone; wymagania RAM są wyższe od rozmiaru pliku. Wybór nie oznacza aktywacji.",
            style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = lightweightOnly, onCheckedChange = { lightweightOnly = it })
            Text("Tylko pliki do 1 GB")
        }
        catalog.links.filter { !lightweightOnly || it.approxMb <= 1000 }.forEach { variant ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(variant.family.removeSuffix("-GGUF"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${variant.quantization} • około ${variant.approxMb} MB", style = MaterialTheme.typography.bodySmall)
                    if (variant.id == selected) Text("Preferowany model", color = MaterialTheme.colorScheme.primary)
                    Button(onClick = {
                        if (busy) return@Button
                        busy = true
                        operationModelId = variant.id
                        message = "Zapisywanie preferowanego wariantu…"
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    AssistantPreferences.setPreferredModel(context, variant.id)
                                }
                                selected = variant.id
                                message = "Preferowany wariant zapisany. Instalację wybierz w katalogu modeli."
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                message = failure.localizedMessage ?: "Nie zapisano preferowanego wariantu."
                            } finally {
                                busy = false
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth().testTag("ai-prefer:${variant.id}"),
                        enabled = !busy) { Text("Ustaw jako preferowany") }
                    if (operationModelId == variant.id) {
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { runCatching { uriHandler.openUri(variant.download) }.onFailure { message = "Nie udało się otworzyć linku." } }) { Text("Pobierz w przeglądarce") }
                    TextButton(onClick = { runCatching { uriHandler.openUri(variant.source) }.onFailure { message = "Nie udało się otworzyć źródła." } }) { Text("Źródło i metadane") }
                }
            }
        }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
        Text("Modele do instalacji wybierz w zweryfikowanym katalogu. Zapisanie preferencji nie pobiera ani nie uruchamia modelu.",
            style = MaterialTheme.typography.bodySmall)
    }
}

