// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal enum class DiscoveryTask(val label: String) {
    TEXT("Modele tekstowe LLM"), VISION("Analiza obrazów VLM"), IMAGE("Generowanie i edycja obrazów")
}

internal enum class TabletProfile(val label: String, val ram: Int) {
    CPU_8("8 GB RAM • bez NPU", 8), NPU_16("16 GB RAM • z NPU", 16);
    companion object {
        fun fromStored(value: String?) = entries.firstOrNull { it.name == value } ?: CPU_8
    }
}

internal data class ModelDiscoveryEntry(val title: String, val repo: String, val task: DiscoveryTask,
    val candidateRamGb: Int, val note: String) {
    val id: String get() = repo
    val source: String get() = "https://huggingface.co/$repo"
    val files: String get() = "$source/tree/main"
    fun fitsProfile(profile: TabletProfile) = candidateRamGb > 0 && candidateRamGb <= profile.ram
}

// Advisory discovery entries, not installation manifests or device certifications.
// A zero RAM target explicitly means external execution only.
internal val tabletModelDiscovery = listOf(
    ModelDiscoveryEntry("Qwen3 0.6B", "Qwen/Qwen3-0.6B-GGUF", DiscoveryTask.TEXT, 8, "Q4_K_M lub Q8_0; jeśli dostępne"),
    ModelDiscoveryEntry("Qwen3 1.7B", "Qwen/Qwen3-1.7B-GGUF", DiscoveryTask.TEXT, 8, "Q4_K_M"),
    ModelDiscoveryEntry("Qwen3 4B", "Qwen/Qwen3-4B-GGUF", DiscoveryTask.TEXT, 8, "Q4_K_M, krótki kontekst"),
    ModelDiscoveryEntry("Qwen3 8B", "Qwen/Qwen3-8B-GGUF", DiscoveryTask.TEXT, 16, "Q4_K_M"),
    ModelDiscoveryEntry("Qwen3.5 0.8B", "lmstudio-community/Qwen3.5-0.8B-GGUF", DiscoveryTask.VISION, 8, "GGUF; sprawdź obsługę obrazu"),
    ModelDiscoveryEntry("Qwen3.5 2B", "lmstudio-community/Qwen3.5-2B-GGUF", DiscoveryTask.VISION, 8, "GGUF + obsługa obrazu"),
    ModelDiscoveryEntry("Qwen3.5 4B", "lmstudio-community/Qwen3.5-4B-GGUF", DiscoveryTask.VISION, 16, "GGUF + obsługa obrazu"),
    ModelDiscoveryEntry("Qwen3-VL 2B Instruct", "Qwen/Qwen3-VL-2B-Instruct-GGUF", DiscoveryTask.VISION, 8, "Q4_K_M + mmproj"),
    ModelDiscoveryEntry("Qwen3-VL 4B Instruct", "Qwen/Qwen3-VL-4B-Instruct-GGUF", DiscoveryTask.VISION, 16, "Q4_K_M + mmproj"),
    ModelDiscoveryEntry("Qwen3-VL 8B Instruct", "Qwen/Qwen3-VL-8B-Instruct-GGUF", DiscoveryTask.VISION, 16, "Q4_K_M + mmproj; krótki kontekst"),
    ModelDiscoveryEntry("Qwen2.5-VL 3B Instruct", "dekthedev/Qwen2.5-VL-3B-Instruct-GGUF", DiscoveryTask.VISION, 8, "Q4_K_M + mmproj; konwersja społeczności"),
    ModelDiscoveryEntry("SmolLM2 360M", "HuggingFaceTB/SmolLM2-360M-Instruct-GGUF", DiscoveryTask.TEXT, 8, "Q4_K_M; bardzo lekki"),
    ModelDiscoveryEntry("SmolLM2 1.7B", "HuggingFaceTB/SmolLM2-1.7B-Instruct-GGUF", DiscoveryTask.TEXT, 8, "Q4_K_M"),
    ModelDiscoveryEntry("Gemma 3 1B", "google/gemma-3-1b-it-qat-q4_0-gguf", DiscoveryTask.TEXT, 8, "Q4_0 QAT; warunki Gemma"),
    ModelDiscoveryEntry("Gemma 3 4B", "google/gemma-3-4b-it-qat-q4_0-gguf", DiscoveryTask.VISION, 16, "Q4_0 QAT; warunki Gemma"),
    ModelDiscoveryEntry("Phi-4-mini 3.8B", "bartowski/microsoft_Phi-4-mini-instruct-GGUF", DiscoveryTask.TEXT, 8, "Q4_K_M; konwersja społeczności"),
    ModelDiscoveryEntry("Mistral 7B v0.3", "bartowski/Mistral-7B-Instruct-v0.3-GGUF", DiscoveryTask.TEXT, 16, "Q4_K_M; konwersja społeczności"),
    ModelDiscoveryEntry("SD-Turbo", "stabilityai/sd-turbo", DiscoveryTask.IMAGE, 8, "Kandydat do testów zoptymalizowanego backendu; licencja Stability"),
    ModelDiscoveryEntry("SDXL-Turbo", "stabilityai/sdxl-turbo", DiscoveryTask.IMAGE, 16, "Kandydat do testów zoptymalizowanego backendu; licencja Stability"),
    ModelDiscoveryEntry("Qwen-Image 20B", "Qwen/Qwen-Image", DiscoveryTask.IMAGE, 0, "Zewnętrzny silnik; brak potwierdzonej wersji mobilnej"),
    ModelDiscoveryEntry("Qwen-Image-2512 20B", "Qwen/Qwen-Image-2512", DiscoveryTask.IMAGE, 0, "Zewnętrzny silnik; pełny model nie jest zalecany na 8/16 GB"),
    ModelDiscoveryEntry("Qwen-Image-Edit-2511 20B", "Qwen/Qwen-Image-Edit-2511", DiscoveryTask.IMAGE, 0, "Edycja obrazów, zewnętrzny silnik"),
)

internal object TabletModelPreferences {
    private fun prefs(context: Context) = context.getSharedPreferences("assistant_settings_v1", Context.MODE_PRIVATE)
    fun profile(context: Context) = TabletProfile.fromStored(prefs(context).getString("tablet_profile", null))
    fun setProfile(context: Context, profile: TabletProfile) {
        check(prefs(context).edit().putString("tablet_profile", profile.name).commit())
    }
    fun preferred(context: Context, task: DiscoveryTask): String? =
        prefs(context).getString("discovery_${task.name}", null)?.takeIf { id ->
            tabletModelDiscovery.any { it.id == id && it.task == task }
        }
    fun select(context: Context, entry: ModelDiscoveryEntry) {
        require(entry in tabletModelDiscovery)
        check(prefs(context).edit().putString("discovery_${entry.task.name}", entry.id).commit())
    }
}

@Composable
internal fun TabletModelDiscoveryPanel() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var profile by remember { mutableStateOf(TabletModelPreferences.profile(context)) }
    var task by remember { mutableStateOf(DiscoveryTask.TEXT) }
    var showExternal by remember { mutableStateOf(false) }
    var selected by remember(task) { mutableStateOf(TabletModelPreferences.preferred(context, task)) }
    var message by remember { mutableStateOf("") }
    Text("Profile sprzętowe i pozostałe modele", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    TabletProfile.entries.forEach { option ->
        Row(Modifier.fillMaxWidth().clickable {
            runCatching { TabletModelPreferences.setProfile(context, option) }
                .onSuccess { profile = option }.onFailure { message = "Nie zapisano profilu." }
        }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = profile == option, onClick = null)
            Text(option.label)
        }
    }
    Text("Profil to filtr orientacyjny. NPU wymaga obsługi konkretnego układu i backendu; nie jest automatycznie wykorzystywane przez GGUF. Sprawdź wolny RAM, miejsce, ABI i licencję.",
        style = MaterialTheme.typography.bodySmall)
    DiscoveryTask.entries.forEach { option ->
        Row(Modifier.fillMaxWidth().clickable { task = option }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = task == option, onClick = null)
            Text(option.label)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = showExternal, onCheckedChange = { showExternal = it })
        Text("Pokaż także modele poza profilem, w tym zewnętrzne")
    }
    tabletModelDiscovery.filter { it.task == task && (showExternal || it.fitsProfile(profile)) }.forEach { entry ->
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(entry.note, style = MaterialTheme.typography.bodySmall)
                Text(if (entry.candidateRamGb == 0) "Tylko źródło zewnętrzne"
                    else if (entry.fitsProfile(profile)) "Kandydat do testów na tym profilu — zgodność niepotwierdzona"
                    else "Poza zalecanym profilem", style = MaterialTheme.typography.bodySmall)
                if (selected == entry.id) Text("Preferowany model tej kategorii", color = MaterialTheme.colorScheme.primary)
                OutlinedButton(onClick = {
                    runCatching { TabletModelPreferences.select(context, entry) }
                        .onSuccess { selected = entry.id }.onFailure { message = "Nie zapisano wyboru." }
                }, modifier = Modifier.fillMaxWidth(), enabled = selected != entry.id) { Text("Wybierz model") }
                OutlinedButton(onClick = {
                    runCatching { uriHandler.openUri(entry.files) }
                        .onFailure { message = "Nie udało się otworzyć plików." }
                }, modifier = Modifier.fillMaxWidth()) { Text("Otwórz pliki do pobrania") }
                TextButton(onClick = { runCatching { uriHandler.openUri(entry.source) } }) { Text("Opis, licencja i wymagania") }
            }
        }
    }
    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
    Text("Wybór jest preferencją, a nie aktywacją. VLM wymagają także zgodnego projektora lub adaptera obrazu. Generatory obrazów wymagają oddzielnego silnika; nie uruchamia ich tekstowy llama.cpp.",
        style = MaterialTheme.typography.bodySmall)
}
