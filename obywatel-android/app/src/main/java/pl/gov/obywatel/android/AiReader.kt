// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

internal fun readerCommand(text: String?) = when (text?.trim()?.lowercase()?.trimEnd('.', '!')) {
    "czytaj", "start" -> "play"
    "pauza", "wstrzymaj" -> "pause"
    "wznów", "kontynuuj" -> "resume"
    "stop", "zatrzymaj" -> "stop"
    "dalej", "następny" -> "next"
    "wstecz", "poprzedni" -> "previous"
    else -> null
}

@Composable
private fun ReaderChoice(label: String, value: String, options: Map<String, String>, select: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text("$label • ${options[value] ?: value} ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (key, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { open = false; select(key) })
            }
        }
    }
}

@Composable
internal fun AiReaderPanel(text: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var engine by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf("") }
    var engines by remember { mutableStateOf(emptyMap<String, String>()) }
    var voices by remember { mutableStateOf(emptyMap<String, String>()) }
    var source by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var speed by remember { mutableStateOf(1f) }
    var format by remember { mutableStateOf(AudioExport.WAV) }
    var status by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<ReadingJob, AudioExport>?>(null) }
    val languages = remember { mapOf("pl" to "Polski", "en" to "Angielski", "de" to "Niemiecki",
        "fr" to "Francuski", "es" to "Hiszpański", "uk" to "Ukraiński", "it" to "Włoski",
        "cs" to "Czeski", "pt" to "Portugalski", "ru" to "Rosyjski") }
    fun request() = ReadingJob(text, engine, voice, source, target, speed)
    fun command(action: String) {
        status = ""
        if (action == "play" && text.isBlank()) { status = "Wprowadź tekst"; return }
        runCatching { ReaderControl.send(context, action, if (action == "play") request() else null) }
            .onFailure { status = "Nie można uruchomić odczytu" }
    }
    val asr = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val action = readerCommand(it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull())
        if (action == null) status = "Nie rozpoznano polecenia" else command(action)
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
        val snapshot = pending
        pending = null
        if (uri != null && snapshot != null) scope.launch {
            saving = true
            try {
                context.exportSpeech(snapshot.first, snapshot.second, uri) { status = it }
                status = "Zapisano ${snapshot.second}"
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { status = e.message ?: "Błąd eksportu" }
            catch (e: LinkageError) { status = "Brak kodera audio" }
            finally { saving = false }
        } else if (uri != null) status = "Ponów eksport po zmianie ekranu"
    }
    Column {
        OutlinedButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Lektor AI ▴" else "Lektor AI ▾") }
        if (expanded) {
            LaunchedEffect(engine) {
                voices = emptyMap()
                try {
                    context.withSpeech(engine) { speech ->
                        engines = speech.engines.associate { it.name to it.label.toString() }
                        voices = speech.localVoices().associate { it.name to "${it.locale} • ${it.name}" }
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { status = "Sprawdź silnik TTS w ustawieniach Androida" }
            }
            Text("Piper wymaga zainstalowanego silnika Android TTS z głosem Piper. Lista obejmuje głosy lokalne.")
            ReaderChoice("Silnik", engine, mapOf("" to "Domyślny") + engines) { engine = it; voice = "" }
            ReaderChoice("Język", source, mapOf("" to "Wykryj automatycznie") + languages) { source = it; voice = "" }
            ReaderChoice("Tłumaczenie", target, mapOf("" to "Wyłączone") + languages) { target = it; voice = "" }
            if (target.isNotEmpty()) Text("ML Kit może pobrać model językowy. Tłumaczenie obejmie też eksport.")
            ReaderChoice("Głos", voice, mapOf("" to "Dobierz do języka") + voices) { voice = it }
            Text("Tempo ${(speed * 100).toInt()}%")
            Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.5f..2f)
            Text(ReaderControl.status.value)
            Row {
                TextButton(onClick = { command("play") }, enabled = text.isNotBlank()) { Text("Czytaj w tle") }
                TextButton(onClick = { command("stop") }) { Text("Stop") }
            }
            Row {
                TextButton(onClick = { command("pause") }) { Text("Pauza") }
                TextButton(onClick = { command("resume") }) { Text("Wznów") }
            }
            Text("Powiedz po naciśnięciu przycisku „czytaj”, „pauza”, „wznów”, „dalej”, „wstecz” lub „stop”.")
            OutlinedButton(onClick = {
                runCatching { asr.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pl-PL")
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)) }
                    .onFailure { status = "Brak rozpoznawania mowy" }
            }) { Text("Polecenie głosowe") }
            ReaderChoice("Format", format.name, AudioExport.entries.associate { it.name to it.name }) {
                format = AudioExport.valueOf(it)
            }
            OutlinedButton(enabled = !saving && text.isNotBlank(), onClick = {
                pending = request() to format
                runCatching { save.launch("Lektor.${format.name.lowercase()}") }
                    .onFailure { pending = null; status = "Brak aplikacji zapisu" }
            }) { Text("Zapisz nagranie") }
            if (saving) Text("Pozostań na tym ekranie do końca eksportu.")
            if (status.isNotBlank()) Text(status)
        }
    }
}
