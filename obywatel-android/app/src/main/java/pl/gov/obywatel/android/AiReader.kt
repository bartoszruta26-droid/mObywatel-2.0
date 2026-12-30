// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
internal fun ReaderChoice(label: String, value: String, options: Map<String, String>, select: (String) -> Unit) {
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
    SimpleMulti8Reader(text)
}

@Composable
private fun ReaderBody(text: String, imported: Boolean, change: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("reader_voice", 0) }
    var guide by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }
    var flacPlayback by remember { mutableStateOf(prefs.getBoolean("flacPlayback", true)) }
    var studio by remember { mutableStateOf(prefs.getBoolean("studio", true)) }
    var engine by remember { mutableStateOf(prefs.getString("engine", "").orEmpty()) }
    var voice by remember { mutableStateOf(prefs.getString("voice", "").orEmpty()) }
    var engines by remember { mutableStateOf(emptyMap<String, String>()) }
    var voices by remember { mutableStateOf(emptyMap<String, String>()) }
    var source by remember { mutableStateOf(prefs.getString("source", "").orEmpty()) }
    var target by remember { mutableStateOf("") }
    var speed by remember { mutableStateOf(prefs.getFloat("speed", 1f)) }
    var format by remember { mutableStateOf(AudioExport.WAV) }
    var status by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<java.io.File, AudioExport>?>(null) }
    val languages = remember { mapOf("pl" to "Polski", "en" to "Angielski", "de" to "Niemiecki",
        "fr" to "Francuski", "es" to "Hiszpański", "uk" to "Ukraiński", "it" to "Włoski",
        "cs" to "Czeski", "sk" to "Słowacki", "bg" to "Bułgarski", "hr" to "Chorwacki", "sl" to "Słoweński", "pt" to "Portugalski", "ru" to "Rosyjski") }
    var activeGraph by remember { mutableStateOf(LocalPolishVoice.active(context)) }
    var graph by remember { mutableStateOf(activeGraph) }
    var autoPrecision by remember { mutableStateOf(LocalPolishVoice.automatic(context)) }
    var cloneLanguage by remember { mutableStateOf("pl") }
    var voiceLanguages by remember { mutableStateOf(emptyMap<String, String>()) }
    var defaultEngine by remember { mutableStateOf("") }
    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refresh++
    }
    var cloneMode by rememberSaveable { mutableStateOf(true) }
    // Legacy TTS screens remain in source but are hidden in the Piper-only release.
    val showLegacyReader = false
    LaunchedEffect(cloneMode) { if (!showLegacyReader && !cloneMode) cloneMode = true }
    var consent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun task(success: String, work: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = "Przygotowywanie głosu…"
        scope.launch {
            try { work(); status = success }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { status = e.message ?: "Błąd przygotowania głosu" }
            catch (e: LinkageError) { status = "Brak biblioteki audio" }
            finally { busy = false }
        }
    }
    var restoreModels by rememberSaveable { mutableStateOf(false) }
    val modelFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            val restore = restoreModels
            task(if (restore) "Przywrócono modele Chatterbox" else "Sprawdzono kopię modeli Chatterbox") {
                LocalPolishVoice.copyModels(context, tree, restore) { status = it }
            }
        }
    }
    var backupPassword by remember { mutableStateOf("") }
    var voiceCopyReport by remember { mutableStateOf("") }
    fun transferVoices(uri: android.net.Uri?, restore: Boolean) {
        if (uri == null || busy) return
        val password = backupPassword
        backupPassword = ""
        if (password.length < 12) { voiceCopyReport = "Ponownie podaj hasło i wybierz plik"; return }
        busy = true
        voiceCopyReport = "Przetwarzanie kopii głosów…"
        scope.launch {
            try { voiceCopyReport = LocalPolishVoice.voiceBackup(context, uri, password, restore) }
            catch (e: CancellationException) { throw e }
            catch (e: java.security.GeneralSecurityException) { voiceCopyReport = "Nieprawidłowe hasło lub uszkodzona kopia" }
            catch (e: Exception) { voiceCopyReport = "Błąd kopii • " + e.message.orEmpty().take(120) }
            finally { busy = false }
        }
    }
    val exportVoices = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        transferVoices(it, false)
    }
    val importVoices = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        transferVoices(it, true)
    }
    var systemVoice by remember { mutableStateOf(SystemReader.enabled(context)) }
    fun setSystemVoice(enable: Boolean) {
        try {
            SystemReader.configure(context, enable)
            systemVoice = enable
            status = if (enable) "Silnik dostępny w ustawieniach Androida" else "Wyłączono głos systemowy"
        } catch (e: Exception) { status = e.message ?: "Nie udało się zmienić ustawień TTS" }
    }
    var style by remember { mutableStateOf(context.readerStyle()) }
    var clean by remember { mutableStateOf(prefs.getBoolean("cleanImport", true)) }
    var pendingSlot by rememberSaveable { mutableStateOf(-1) }
    var importReport by rememberSaveable { mutableStateOf("") }
    var clips by rememberSaveable(style.slot) { mutableStateOf(arrayListOf<android.net.Uri>()) }
    fun saveClips(slot: Int, uris: List<android.net.Uri>, append: Boolean = false) {
        when {
            uris.isEmpty() -> importReport = "Nie wybrano nagrania"
            slot !in 0..7 || slot != style.slot -> importReport = "Wybierz profil i ponownie wskaż plik"
            systemVoice || busy -> importReport = "Wyłącz udostępnianie głosu i poczekaj na zakończenie pracy lektora"
            else -> {
                importReport = "Import do profilu ${slot + 1}…"
                task("Zapisano próbkę") {
                    try {
                        val fallback = LocalPolishVoice.references(context, uris, clean, expectedSlot = slot, append = append)
                        val ms = LocalPolishVoice.durationMs(context, slot)
                        check(ms >= 3000) { "Nie potwierdzono zapisu próbki" }
                        clips = arrayListOf()
                        importReport = "Głos ${slot + 1} • zapisano $ms ms" +
                            (if (append) " • dodano ${uris.size}. Ponów dopasowanie Multi8, aby uwzględnić nowe nagrania." else "") +
                            if (fallback) " • użyto WAV PCM bez odszumiania i SoXR" else ""
                    } catch (e: CancellationException) {
                        importReport = "Przerwano import"
                        throw e
                    } catch (e: Exception) {
                        importReport = "Import nieudany • " + (e.message ?: e.javaClass.simpleName)
                        throw e
                    } catch (e: LinkageError) {
                        importReport = "Błąd biblioteki audio"
                        throw e
                    }
                }
            }
        }
    }
    val importVoice = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val slot = pendingSlot
        pendingSlot = -1
        expanded = true
        cloneMode = true
        val combined = (clips + uris).distinct()
        when {
            slot != style.slot -> importReport = "Profil zmieniony. Wybierz nagrania ponownie."
            uris.isEmpty() -> importReport = "Anulowano wybór"
            combined.size > VoiceTakes.LIMIT -> importReport = "Możesz dodać maksymalnie 20 nagrań"
            else -> {
                clips = ArrayList(combined)
                importReport = "Wybrano ${clips.size} z 20. Dodaj kolejne lub zapisz profil."
            }
        }
    }
    var dictionary by remember { mutableStateOf(prefs.getString(Pronunciation.KEY, "").orEmpty()) }
    var draft by remember { mutableStateOf(dictionary) }
    var editing by remember { mutableStateOf(false) }
    var polish by remember { mutableStateOf(true) }
    var comparison by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf(false) }
    fun usesPersonalSamples() = (listOf(style.slot, style.dialogue) + style.cast.values).filter { it in 0..7 }.any {
        Multi8.selected(context, it).blend != null || prefs.contains("dsp-$it")
    }
    fun request() = if (cloneMode) {
        check(consent || !usesPersonalSamples()) { "Potwierdź zgodę na użycie głosu" }
        ReadingJob(text, "", "", "pl", "", 1f, studio, true, polish, dictionary, style)
    } else ReadingJob(text, engine, voice, source, target, speed, studio, normalizePolish = polish, dictionary = dictionary, style = style)
    fun command(action: String) {
        if (action == "play" && cloneMode && !consent && usesPersonalSamples()) { status = "Potwierdź zgodę na użycie głosu"; return }
        status = ""
        if (action == "play" && text.isBlank()) { status = "Wprowadź tekst"; return }
        runCatching { ReaderControl.send(context, action, if (action == "play") request() else null) }
            .onFailure { status = "Nie można uruchomić odczytu" }
    }
    val doc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) task("Dokument gotowy") { change(ReaderBooks.read(context, uri)) }
    }
    var bookJob by remember { mutableStateOf<ReadingJob?>(null) }
    val book = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val snapshot = bookJob
        bookJob = null
        if (uri != null && snapshot != null) task("Zapisano audiobook") {
            ReaderBooks.audiobook(context, uri, snapshot) { status = it }
        }
    }
    val asr = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val action = readerCommand(it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull())
        if (action == null) status = "Nie rozpoznano polecenia" else command(action)
    }
    DisposableEffect(Unit) { onDispose { pending?.first?.delete() } }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
        val snapshot = pending
        pending = null
        if (snapshot == null || uri == null) {
            snapshot?.first?.delete()
            status = "Anulowano zapis"
            saving = false
        } else scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { out ->
                        snapshot.first.inputStream().use { check(it.copyTo(out)==snapshot.first.length()) }
                    }
                }
                status = "Zapisano ${snapshot.second}"
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { status = e.message ?: "Błąd zapisu" }
            finally { snapshot.first.delete(); saving = false }
        }
    }
    Column {
        OutlinedButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Lektor AI ▴" else "Lektor AI ▾") }
        if (expanded) {
            Text("Odtwarzanie", style = MaterialTheme.typography.titleMedium)
            if (!imported) Text(if (text.isBlank()) "Wybierz dokument lub wróć do tekstu w aplikacji." else text.take(140), maxLines = 3)
            Text(ReaderControl.status.value)
            if (ReaderControl.quality.value.isNotBlank()) Text(ReaderControl.quality.value)
            if (ReaderControl.sentence.value.isNotBlank()) Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(ReaderControl.sentence.value, style = MaterialTheme.typography.titleMedium)
            }
            Row {
                TextButton(onClick = { command("play") }, enabled = text.isNotBlank() && !busy && !saving) { Text("Czytaj w tle") }
                TextButton(onClick = { command("stop") }) { Text("Stop") }
            }
            Row {
                TextButton(onClick = { command("pause") }) { Text("Pauza") }
                TextButton(onClick = { command("resume") }) { Text("Wznów") }
            }
            if (status.isNotBlank() && !saving) Text(status)
            ReaderDetails("Sterowanie głosem") {
                Text("Powiedz po naciśnięciu przycisku „czytaj”, „pauza”, „wznów”, „dalej”, „wstecz” lub „stop”.")
                OutlinedButton(onClick = {
                    runCatching { asr.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pl-PL")
                        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)) }
                        .onFailure { status = "Brak rozpoznawania mowy" }
                }) { Text("Polecenie głosowe") }
            }
            if (cloneMode) Multi8Live(style, studio,
                !busy && !saving && (consent || !usesPersonalSamples()), refresh)
            ReaderTools(style, cloneMode, busy, imported, text, { style = it; context.saveStyle(it) },
                { doc.launch(arrayOf("application/pdf", "application/epub+zip", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/*")) },
                { change(null) }, { address -> task("Strona gotowa") { change(ReaderBooks.web(address)) } })
            if (showLegacyReader) LaunchedEffect(engine, refresh) {
                voices = emptyMap()
                try {
                    context.withSpeech(engine) { speech ->
                        engines = speech.engines.associate { it.name to it.label.toString() }
                        defaultEngine = speech.defaultEngine.orEmpty()
                        voiceLanguages = speech.localVoices().associate { it.name to it.locale.language }
                        voices = speech.localVoices().associate { it.name to "${it.locale} • ${it.name}" }
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { status = "Sprawdź silnik TTS w ustawieniach Androida" }
            }
            if (showLegacyReader) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Switch(enabled = !busy, checked = cloneMode, onCheckedChange = {
                    cloneMode = it
                    consent = false
                })
                Text(" Chatterbox i Piper • własny głos lokalnie")
            }
            if (cloneMode) {
            Text("Piper Multi8 High", style = MaterialTheme.typography.titleMedium)
                if (showLegacyReader) {
                Text("Kopia Chatterbox po odinstalowaniu • wybierz lokalny folder Dokumenty/Modele AI. Bez nagrań i profili głosu. Pozostań na ekranie do zakończenia.")
                OutlinedButton(enabled = !busy && !saving, onClick = {
                    restoreModels = false
                    modelFolder.launch(null)
                }) { Text("Zapisz modele Chatterbox w folderze") }
                OutlinedButton(enabled = !busy && !saving, onClick = {
                    restoreModels = true
                    modelFolder.launch(null)
                }) { Text("Przywróć Chatterbox z folderu") }
                }
                if (showLegacyReader) {
                Text("1. Modele Chatterbox Multilingual z Hugging Face. Pobieraj przez Wi-Fi i zostaw ekran otwarty. Warianty współdzielą część plików.")
                LaunchedEffect(busy, autoPrecision) {
                    if (!busy) activeGraph = LocalPolishVoice.active(context)
                }
                if (!busy) ReaderChoice("Precyzja", if (autoPrecision) "AUTO" else "manual",
                    mapOf("AUTO" to "AUTO • preferuj Q4", "manual" to "Ręcznie")) { choice ->
                    if (choice == "AUTO") {
                        LocalPolishVoice.useAutomatic(context)
                        autoPrecision = true
                    } else if (LocalPolishVoice.installed(context, activeGraph)) {
                        LocalPolishVoice.activate(context, activeGraph)
                        autoPrecision = false
                    } else status = "Pobierz i aktywuj wybrany model"
                }
                if (autoPrecision) Text("AUTO wybiera pierwszy z zainstalowanych • Q4, Q4F16, FP16, FP32.")
                Text("Wybrany wariant: ${LocalPolishVoice.models[activeGraph]}")
                if (!busy) ReaderChoice("Wariant", graph, LocalPolishVoice.models) { graph = it }
                if (graph.endsWith("f16") || graph.endsWith("fp16")) Text("Wariant eksperymentalny. Zgodność FP16 zależy od urządzenia. W razie błędu wybierz Q4.")
                if (graph == "language_model") Text("FP32 wymaga więcej RAM. Na słabszym urządzeniu zacznij od Q4.")
                val installed = remember(graph, busy) { LocalPolishVoice.installed(context, graph) }
                if (!installed) OutlinedButton(enabled = !busy, onClick = {
                    val chosen = graph
                    task("Pobrano pliki. Wybierz aktywację modelu.") {
                        LocalPolishVoice.install(context, chosen) { status = it }
                    }
                }) { Text("Pobierz wybrany model") }
                else OutlinedButton(enabled = !busy && activeGraph != graph, onClick = {
                    runCatching { LocalPolishVoice.activate(context, graph) }
                        .onSuccess { autoPrecision = false; activeGraph = graph; status = "Model aktywny przy następnym odczycie" }
                        .onFailure { status = "Sprawdź pliki modelu" }
                }) { Text(if (activeGraph == graph) "Pliki modelu aktywne" else "Aktywuj model") }
                ReaderChoice("Język Chatterbox", cloneLanguage, languages.filterKeys { it in listOf("pl","en","ru") }) {
                    cloneLanguage = it
                }
                }
                Text("Wybierz głos bazowy albo dopasuj go do swoich nagrań. Podczas odczytu działa wyłącznie Piper.")
                if (!systemVoice && !busy) {
                    val nameKey = "voiceName-" + style.slot
                    var name by remember(nameKey) { mutableStateOf(prefs.getString(nameKey, "").orEmpty()) }
                    val profiles = (0..7).associate {
                        val label = if (it == style.slot) name else prefs.getString("voiceName-$it", "").orEmpty()
                        it.toString() to ("Głos " + (it+1) + (if (label.isBlank()) "" else " • $label") +
                        if (LocalPolishVoice.hasVoice(context, it)) " • zapisany" else " • pusty") }
                    ReaderChoice("Biblioteka", style.slot.toString(), profiles) {
                        importReport = ""
                        prefs.edit().putInt("slot", it.toInt()).apply()
                        style = style.copy(slot = it.toInt(), dialogue = -1, cast = emptyMap())
                        clips = arrayListOf()
                        importReport = ""
                        consent = false
                    }
                    if (showLegacyReader && !LocalPolishVoice.hasVoice(context, style.slot)) {
                        val pkg = engine.ifBlank { defaultEngine }
                        val choices = voices.filterKeys { voiceLanguages[it] == cloneLanguage }
                        var preset by remember(engine, choices, cloneLanguage) { mutableStateOf(choices.keys.firstOrNull().orEmpty()) }
                        ReaderChoice("Silnik wzorca", engine, mapOf("" to "Domyślny") + engines.filterKeys { it != context.packageName }) {
                            engine = it
                            voice = ""
                            voices = emptyMap()
                            consent = false
                        }
                        if (pkg.isBlank() || pkg == context.packageName || choices.isEmpty()) {
                            Text("Brak głosu offline dla tego języka. Zmień silnik lub pobierz dane głosu w ustawieniach syntezy mowy Androida.")
                            TextButton(onClick = { refresh++ }) { Text("Odśwież głosy") }
                        } else {
                            ReaderChoice("Głos offline", preset, choices) { preset = it; consent = false }
                            val language = cloneLanguage
                            val phrase = when (language) {
                                "en" -> "On a quiet summer morning we followed the winding path through the forest to a small lake surrounded by trees."
                                "ru" -> "Тихим летним утром мы пошли по узкой лесной тропинке к маленькому озеру в окружении высоких деревьев."
                                else -> "W pogodny letni poranek poszliśmy wąską leśną ścieżką nad niewielkie jezioro otoczone wysokimi drzewami."
                            }
                            val selected = preset
                            val job = ReadingJob(phrase, pkg, selected, language, "", 1f, false)
                            TextButton(onClick = {
                                task("Odtworzono głos Androida") {
                                    context.renderSpeech(job, prepared = language to listOf(phrase)) { _, _, _ -> }
                                }
                            }) { Text("Posłuchaj bez klonowania") }
                            OutlinedButton(enabled = consent && !saving, onClick = {
                                val slot = style.slot
                                task("Zapisano wzorzec z Androida. Uruchom test Chatterbox.") {
                                    val folder = java.io.File(context.cacheDir, java.util.UUID.randomUUID().toString())
                                    check(folder.mkdir())
                                    try {
                                        context.renderSpeech(job, folder, language to listOf(phrase)) { _, _, _ -> }
                                        val wav = java.io.File(folder, "0.wav")
                                        LocalPolishVoice.references(context, listOf(android.net.Uri.fromFile(wav)), false, slot)
                                        if (name.isBlank()) prefs.edit().putString(nameKey, selected.take(40)).apply()
                                    } finally { folder.deleteRecursively() }
                                }
                            }) { Text("Utwórz profil Chatterbox z głosu offline") }
                        }
                    }
                    OutlinedTextField(value = name, singleLine = true, label = { Text("Nazwa profilu") },
                        onValueChange = {
                            name = it.take(40)
                            prefs.edit().putString(nameKey, name).apply()
                            style = style.copy(cast = emptyMap())
                            consent = false
                        })
            ReaderDetails("Obsada dialogów") {
                        CastControls(style, { style = it; consent = false }, name)
                        ReaderChoice("Kwestie po myślniku", style.dialogue.toString(), mapOf("-1" to "Narrator") +
                            profiles.filterKeys { LocalPolishVoice.hasVoice(context, it.toInt()) }) {
                            style = style.copy(dialogue = it.toInt(), cast = emptyMap())
                            consent = false
                        }
            }
                }
                Row {
                    Checkbox(checked = consent, onCheckedChange = { consent = it })
                    Text("Mam zgodę na używanie wszystkich wybranych głosów do klonowania i odczytu.")
                }
                Multi8Panel(style, consent, busy || saving, systemVoice, { busy = it }) { refresh++ }
            ReaderDetails("Moje nagrania i odszumianie") {
                    Text("Dodaj do 20 nagrań tej samej osoby, każde od 3 do 20 s. Analiza DSP zapisze korekcję barwy dla wybranego głosu Multi8.")
                    if (!systemVoice && !busy) {
                        Row { Checkbox(checked = clean, onCheckedChange = {
                            clean = it
                            prefs.edit().putBoolean("cleanImport", it).apply()
                        }); Text("Automatyczne odszumianie i usuwanie ciszy na początku") }
                    }
                    Text("Aplikacja przechowa oryginały w prywatnym profilu aż do zastąpienia lub usunięcia próbki.")
                    TextButton(enabled = consent && !busy && !systemVoice && clips.size < VoiceTakes.LIMIT, onClick = {
                        pendingSlot = style.slot
                        importVoice.launch(arrayOf("audio/*", "application/octet-stream"))
                    }) {
                        Text("Dodaj nagranie • ${clips.size}/20")
                    }
                    if (clips.isNotEmpty() && !systemVoice && !busy) {
                        val existing = LocalPolishVoice.hasVoice(context, style.slot)
                        if (existing) {
                            Text("Dodawaj wyłącznie nagrania tej samej osoby. Limit całego profilu to 20 nagrań po 20 sekund.")
                            OutlinedButton(enabled = consent, onClick = { saveClips(style.slot, clips.toList(), append = true) }) {
                                Text("Dodaj do profilu ${style.slot + 1} i zachowaj głos Piper")
                            }
                            Text("Zastąpienie usuwa wcześniejsze nagrania i przypisanie głosu bazowego.")
                        }
                        OutlinedButton(enabled = consent, onClick = { saveClips(style.slot, clips.toList()) }) {
                            Text(if (existing) "Zastąp nagrania profilu • ${clips.size}" else "Zapisz profil • nagrania: ${clips.size}")
                        }
                        TextButton(onClick = { clips = arrayListOf(); importReport = "" }) { Text("Wyczyść wybór") }
                    }
                    TextButton(enabled = !busy, onClick = {
                        consent = false
                        style = style.copy(cast = emptyMap(), dialogue = -1)
                        clips = arrayListOf()
                        setSystemVoice(false)
                        command("stop")
                        importReport = ""
                        task("Usunięto kopię próbki z aplikacji") { LocalPolishVoice.reference(context, null) }
                    }) { Text("Usuń próbkę i modele Piper tego profilu") }
            }
                if (importReport.isNotBlank()) Text(importReport)
                if (showLegacyReader) {
                PiperColorPanel(style.slot, consent, busy || saving, systemVoice, engines, refresh) { refresh++ }
                if (PiperSource.read(context, style.slot) == null)
                    PiperPanel(style, consent, systemVoice, busy || saving, { busy = it })
                val readyForTest = LocalPolishVoice.ready(context)
                if (!readyForTest && !busy && importReport.isBlank()) Text(if (!LocalPolishVoice.installed(context, activeGraph)) "Brak plików wybranego modelu" else "Brak próbki w wybranym profilu")
                else if (!consent) Text("Potwierdź zgodę, aby uruchomić test")
                VoiceProbe(style, cloneLanguage, !busy && !saving, readyForTest && consent && !busy && !saving && ReaderControl.status.value.isBlank()) { busy = it }
                }
            Text("Płynność i jakość odczytu", style = MaterialTheme.typography.titleMedium)
                ReadingPlanPanel(style, !busy && !saving) { style = it; context.saveStyle(it) }
                Text("Pauza między zdaniami • ${style.sentenceGap} ms")
                Slider(value=style.sentenceGap.toFloat(), valueRange=0f..1200f, steps=59, enabled=!busy && !saving,
                    onValueChange={ val next=style.copy(sentenceGap=kotlin.math.round(it/20f).toInt()*20)
                        style=next
                        context.saveStyle(next)
                    })
                Text("0 ms wyłącza dodaną pauzę. Przy dłuższym oddechu lub pauzie fragmentu obowiązuje większa wartość. Ręczne SSML ma pierwszeństwo.")
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Switch(checked = studio, enabled = !busy, onCheckedChange = {
                        studio = it
                        prefs.edit().putBoolean("studio", it).apply()
                    })
                    Text("SoXR HQ • 92 kHz")
                }
                if (studio) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Switch(checked = flacPlayback, enabled = !busy && !saving, onCheckedChange = {
                            flacPlayback = it
                            prefs.edit().putBoolean("flacPlayback", it).apply()
                        })
                        Text(" Czytaj jak z pliku FLAC")
                    }
                    Text(if (flacPlayback) "Lektor łączy od 3 do 10 fragmentów zgodnie z ustawieniem bufora. Pierwszy blok wymaga przygotowania. Kolejny powstaje w tle."
                        else "Szybki start • strumień PCM")
                }
            ReaderDetails("Diagnostyka syntezy i SoXR") {
                    val lastReport by LocalPolishVoice.diagnostic.collectAsState()
                    if (lastReport.isNotBlank()) {
                        Text("Ostatni fragment głosu • $lastReport")
                        Text("RTF poniżej 1 oznacza, że synteza trwała krócej niż nagranie. Pomiar nie obejmuje resamplingu ani odtwarzania.")
                    }
                    TextButton(enabled = !busy, onClick = {
                        task("Sprawdzono SoXR") { importReport = context.readerStudioProbe() }
                    }) { Text("Sprawdź SoXR 92 kHz") }
                    Text("Wyłącz 92 kHz, jeśli zależy Panu na minimalnym opóźnieniu lub sterownik audio odrzuca ten format.")
            }
            Text("Głos systemowy Androida", style = MaterialTheme.typography.titleMedium)
                Text("Po odsłuchu możesz udostępnić głos Androidowi. Inne aplikacje będą mogły czytać dowolny tekst i zapisywać nagrania tym głosem. Przed zmianą próbki wyłącz udostępnianie.")
                var askShare by remember(style.slot) { mutableStateOf(false) }
                val blockReason = when {
                    busy -> "Zakończ lub przerwij bieżący test."
                    clips.isNotEmpty() -> "Zapisz profil lub wyczyść wybór nagrań."
                    !SystemReader.ready(context) -> "Pobierz Multi8 High."
                    else -> ""
                }
                Row(modifier = Modifier.toggleable(value = systemVoice, role = Role.Switch,
                    enabled = systemVoice || blockReason.isEmpty(),
                    onValueChange = { if (it) askShare = true else setSystemVoice(false) }),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Switch(checked = systemVoice, enabled = systemVoice || blockReason.isEmpty(), onCheckedChange = null)
                    Text(" Udostępnij mój głos aplikacjom Androida")
                }
                if (!systemVoice && blockReason.isNotEmpty()) Text(blockReason)
                if (askShare) AlertDialog(
                    onDismissRequest = { askShare = false },
                    title = { Text("Udostępnić głos ${style.slot + 1}?") },
                    text = { Text("Potwierdzam zgodę na klonowanie i udostępnienie tego głosu. Inne aplikacje będą mogły generować i zapisywać dowolne wypowiedzi tym głosem.") },
                    confirmButton = { TextButton(enabled = blockReason.isEmpty(), onClick = {
                        askShare = false
                        consent = true
                        setSystemVoice(true)
                    }) { Text("Zgadzam się i udostępniam") } },
                    dismissButton = { TextButton(onClick = { askShare = false }) { Text("Anuluj") } }
                )
                if (systemVoice) {
                    Text("Wybierz preferowany silnik systemowy Lektor AI • Piper PL, język polski i uruchom przykład. Przed wyłączeniem przywróć poprzedni silnik.")
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                            .onFailure { status = "W ustawieniach Androida wyszukaj Synteza mowy" }
                    }) { Text("Wybierz silnik w Androidzie") }
                }
            ReaderDetails("Kopia i przywracanie głosów") {
                    Text("Osobna szyfrowana kopia głosów • nazwy, próbki, dostępne klony oraz oryginały nagrań dodanych od tej wersji. Import pomija zajęte profile. Zachowaj hasło poza aplikacją.")
                    OutlinedTextField(value = backupPassword, onValueChange = { backupPassword = it },
                        singleLine = true, enabled = !busy,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        label = { Text("Hasło kopii • min. 12 znaków") })
                    OutlinedButton(enabled = !busy && !saving && backupPassword.length >= 12,
                        onClick = { exportVoices.launch("glosy.aria-voices") }) { Text("Zapisz kopię głosów") }
                    OutlinedButton(enabled = !busy && !saving && !systemVoice && backupPassword.length >= 12,
                        onClick = { consent = false; importVoices.launch(arrayOf("*/*")) }) { Text("Przywróć głosy") }
                    if (voiceCopyReport.isNotBlank()) Text(voiceCopyReport)
            }
            } else {
            OutlinedButton(onClick = { guide = !guide }) { Text("Jak zainstalować głos neuronowy Piper?") }
            if (guide) {
                Text("1. Jeśli masz już silnik z polskim głosem Piper, przejdź do kroku 3. W przeciwnym razie otwórz wydania HayaiTTS. Sprawdź zgodność z telefonem i zainstaluj APK z oficjalnego wydania stabilnego.")
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://github.com/HayaiApp/HayaiTTS/releases/latest"))) }
                        .onFailure { status = "Otwórz github.com/HayaiApp/HayaiTTS/releases w przeglądarce" }
                }) { Text("Wydania HayaiTTS na GitHubie") }
                Text("2. Otwórz HayaiTTS. W katalogu Browse znajdź pl-PL, np. Gosia lub Darkman (ok. 67 MB). Pobierz model Piper i odsłuchaj go w silniku. Ustaw go jako aktywny głos.")
                Text("3. W ustawieniach Androida wyszukaj Synteza mowy. Sprawdź dostępność silnika. Po powrocie odśwież listę i wybierz poniżej silnik oraz polski głos lokalny.")
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                        .onFailure { status = "Otwórz ręcznie ustawienia telefonu i wyszukaj Synteza mowy" }
                }) { Text("Ustawienia syntezy mowy") }
                TextButton(onClick = {
                    engine = ""; voice = ""; source = "pl"; target = ""; refresh++
                    status = "Wybierz silnik i głos z odświeżonej listy"
                }) { Text("Odśwież silniki i ustaw język polski") }
                Text("4. Porównaj głosy na tej samej próbce. Próbka zastąpi trwający odczyt. Po wyborze zapisz ustawienia.")
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Switch(checked = studio, onCheckedChange = { studio = it })
                Text(" Odczyt 92 kHz • SoXR HQ")
            }
            Text("Model głosu nadaje intonację. Tryb 92 kHz przelicza gotową mowę i może wydłużyć przerwy. Android może zmienić częstotliwość na wyjściu.")
            ReaderChoice("Silnik", engine, mapOf("" to "Domyślny") + engines) { engine = it; voice = "" }
            ReaderChoice("Język", source, mapOf("" to "Wykryj automatycznie") + languages) { source = it; voice = "" }
            ReaderChoice("Tłumaczenie", target, mapOf("" to "Wyłączone") + languages) { target = it; voice = "" }
            if (target.isNotEmpty()) Text("ML Kit może pobrać model językowy. Tłumaczenie obejmie też eksport.")
            val chosenLanguage = target.ifBlank { source }
            val matching = voices.filterKeys { chosenLanguage.isEmpty() || voiceLanguages[it] == chosenLanguage }
            Text("Głosy offline w wybranym języku: ${matching.size}. Instalator zależy od silnika. W HayaiTTS wyszukaj np. meski_wg_glos lub Darkman.")
            TextButton(onClick = {
                val pkg = engine.ifBlank { defaultEngine }
                if (pkg.isBlank()) status = "Wybierz silnik mowy"
                else runCatching {
                    installer.launch(Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage(pkg))
                }.onFailure {
                    val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                    runCatching { installer.launch(requireNotNull(launch)) }
                        .onFailure { status = "Otwórz ustawienia syntezy mowy i pobierz głosy w wybranym silniku" }
                }
            }) { Text("Pobierz głosy w wybranym silniku") }
            TextButton(onClick = { refresh++ }) { Text("Odśwież głosy offline") }
            ReaderChoice("Głos", voice, mapOf("" to "Dobierz do języka") + matching) {
                voice = it
                if (target.isBlank() && it.isNotBlank()) source = voiceLanguages[it] ?: source
            }
            val toneEngine = engine.ifBlank { defaultEngine }
            if (voice in matching && voiceLanguages[voice]=="pl" && voice.isNotBlank() && toneEngine.isNotBlank() && toneEngine != context.packageName) {
                val slot = style.slot
                val key = PiperTone.key(toneEngine,voice,slot)
                var amount by remember(key) { mutableStateOf(prefs.getInt(key,100).toFloat()) }
                var agreed by remember(key) { mutableStateOf(false) }
                if (LocalPolishVoice.hasVoice(context,slot)) {
                    Text("Dostosuj głos Piper do profilu Chatterbox ${slot+1} • do ${amount.toInt()}%")
                    Text("Wybierz np. meski_wg_glos lub Darkman. Lektor porówna próbę bez korekcji z maksymalnie trzema wariantami i zapisze najlepszy do odczytu i eksportu. 0% wyłącza efekt.")
                    Slider(value=amount, onValueChange={ amount=it }, valueRange=0f..100f, enabled=!busy)
                    Checkbox(checked=agreed, onCheckedChange={ agreed=it }, enabled=!busy)
                    Text("Profil Chatterbox zawiera tylko moje rzeczywiste nagrania. Użyj ich i wektora mówcy.")
                    OutlinedButton(enabled=!busy && (agreed || amount.toInt()==0), onClick={
                        val value = amount.toInt()
                        val selectedVoice = voice
                        busy=true
                        scope.launch {
                            try {
                                status="Porównywanie barwy z wektorem Chatterbox…"
                                val result = if (value==0) null else PiperTone.calibrate(context,slot,toneEngine,selectedVoice,value)
                                val level = result?.level ?: 0
                                prefs.edit().putInt(key,level).putString("$key:source",result?.hash)
                                    .putString("$key:scores",result?.scores).apply()
                                amount=level.toFloat()
                                status="Zapisano dopasowanie dla $selectedVoice • $level%"
                            } catch (e: CancellationException) { throw e }
                            catch (e: Exception) { status=e.message ?: "Błąd profilu" }
                            finally { busy=false }
                        }
                    }) { Text(if (amount.toInt()==0) "Wyłącz dopasowanie" else "Porównaj i zapisz barwę") }
                } else Text("Aby dopasować barwę, dodaj nagrania do profilu ${slot+1} w trybie Chatterbox.")
            }
            }
            Text("Wymowa i odsłuch", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Switch(checked = polish, onCheckedChange = { polish = it })
                Text(" Polska wymowa liczb, dat i skrótów")
            }
            TextButton(onClick = { editing = !editing }) { Text("Własny słownik polskiej wymowy") }
            if (editing) {
                Text("Jedno hasło w wierszu, np. MRI=em er i. Wielkość liter ma znaczenie. Słownik działa także w systemowym głosie Piper. Nie wpisuj danych pacjentów.")
                OutlinedTextField(value = draft, onValueChange = { draft = it }, minLines = 2,
                    maxLines = 6, label = { Text("Hasło=wymowa") })
                TextButton(onClick = {
                    runCatching { Pronunciation.parse(draft) }
                        .onSuccess {
                            dictionary = draft
                            prefs.edit().putString(Pronunciation.KEY, draft).apply()
                            status = "Zapisano słownik na urządzeniu"
                            editing = false
                        }.onFailure { status = it.message.orEmpty() }
                }) { Text("Sprawdź i zapisz słownik") }
            }
            if (polish && text.isNotBlank() && (if (cloneMode) cloneLanguage == "pl" else target.ifBlank { source } in listOf("", "pl"))) {
                TextButton(onClick = { preview = !preview }) { Text("Podgląd polskiej wymowy oryginału") }
                if (preview) {
                    val excerpt = text.take(1500)
                    val summary = remember(excerpt, style, cloneMode, dictionary) {
                        runCatching {
                            ReaderScene.plan(excerpt, "pl", if (cloneMode) 110 else 450, style, true, dictionary, multilingual = cloneMode)
                                .take(8).joinToString("\n") { line ->
                                    val phrase = style.forPhrase(line)
                                    val pause = ReaderScript.pauseMs(line)
                                    (if (cloneMode) "Głos ${phrase.slot+1} • " else "") +
                                        ReaderScript.plain(line) + if (pause > 0) " [${pause} ms]" else ""
                                }
                        }.getOrElse { "Nie udało się przygotować podglądu" }
                    }
                    Text(summary)
                }
            }
            OutlinedTextField(value = comparison, onValueChange = { comparison = it.take(100) },
                label = { Text("Własna próbka porównawcza (do 100 znaków)") },
                placeholder = { Text("Puste pole używa przykładu w wybranym języku") }, maxLines = 3)
            TextButton(enabled = !cloneMode || ((consent || !usesPersonalSamples()) && !busy), onClick = {
                val language = if (cloneMode) cloneLanguage else target.ifBlank { source.ifBlank { "pl" } }
                val sentence = if (comparison.isNotBlank()) comparison else when (language) {
                    "pl" -> "Dzień dobry! Czy słyszysz różnicę? Spotkajmy się o 08:05. Weź 2 kg jabłek."
                    "en" -> "Good morning! Can you hear the difference? Let's meet at eight."
                    "ru" -> "Доброе утро! Вы слышите разницу? Встретимся в восемь."
                    "cs" -> "Dobré ráno! Slyšíte rozdíl?"
                    "sk" -> "Dobré ráno! Počujete rozdiel?"
                    "uk" -> "Доброго ранку! Ви чуєте різницю?"
                    else -> ""
                }
                if (sentence.isBlank()) { status = "Wpisz tekst do odsłuchu"; return@TextButton }
                val sample = request().copy(text = sentence, source = language, target = "")
                runCatching { ReaderControl.send(context, "play", sample) }
                    .onFailure { status = "Nie udało się uruchomić próbki" }
            }) { Text("Odsłuchaj wybrany głos") }
            if (!cloneMode) TextButton(onClick = {
                prefs.edit().putString("engine", engine).putString("voice", voice).putString("source", source)
                    .putBoolean("studio", studio).putFloat("speed", speed).apply()
                status = "Zapisano silnik, głos, tempo i tryb odczytu"
            }) { Text("Zapisz wybór głosu i trybu") }
            if (!cloneMode) Text("Tempo ${(speed * 100).toInt()}%")
            if (!cloneMode) Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.5f..2f)
            Text("Audiobook", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(enabled = !busy && !saving && text.isNotBlank() && (!cloneMode || consent || !usesPersonalSamples()), onClick = {
                bookJob = request()
                runCatching { book.launch("Audiobook.zip") }.onFailure { bookJob = null; status = "Brak aplikacji zapisu" }
            }) { Text("Audiobook • rozdziały MP3 w ZIP") }
            Text("Zapis pliku audio", style = MaterialTheme.typography.titleMedium)
            Text("Eksport z bieżącym ustawieniem głosu, SSML i korektorem. WAV i FLAC • 92 kHz / 24 bity. MP3, AAC i OGG • 48 kHz.")
            if (!saving) ReaderChoice("Format", format.name, AudioExport.entries.associate { it.name to it.name }) {
                format = AudioExport.valueOf(it)
            }
            if (saving) Text("Pozostań na tym ekranie do końca eksportu.")
            if (status.isNotBlank()) Text(status)
            OutlinedButton(enabled = !busy && !saving && text.isNotBlank() && (!cloneMode || consent || !usesPersonalSamples()), onClick = {
                val job = request()
                val chosen = format
                saving = true
                scope.launch {
                    var tmp: java.io.File? = null
                    var launched = false
                    try {
                        val file = java.io.File.createTempFile("reader-final-", "."+chosen.name.lowercase(), context.cacheDir)
                        tmp = file
                        context.exportSpeech(job,chosen,android.net.Uri.fromFile(file)) { status = it }
                        ensureActive()
                        check(file.length()>0)
                        pending = file to chosen
                        status = "Gotowe • wybierz miejsce zapisu"
                        save.launch("Lektor.${chosen.name.lowercase()}")
                        launched = true
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { status = e.message ?: "Błąd eksportu" }
                    catch (_: LinkageError) { status = "Brak kodera audio" }
                    finally { if (!launched) { pending = null; tmp?.delete(); saving = false } }
                }
            }) { Text("Przygotuj i zapisz $format") }
        }
    }
}

@Composable
private fun ReaderTools(style: ReaderStyle, clone: Boolean, busy: Boolean, imported: Boolean,
    text: String, update: (ReaderStyle) -> Unit, pick: () -> Unit, clear: () -> Unit, web: (String) -> Unit) {
    val context = LocalContext.current
    var show by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }
    TextButton(onClick = { show = !show }) { Text(if (show) "Ukryj dokumenty i ustawienia brzmienia ▴" else "Dokumenty, brzmienie i akceleracja ▾") }
    if (imported) {
        Text("Odczyt z importu • " + text.take(100))
        TextButton(onClick = clear) { Text("Wróć do tekstu z aplikacji") }
    }
    if (!show) return
    OutlinedButton(enabled = !busy, onClick = pick) { Text("PDF, DOCX, EPUB, HTML lub tekst") }
    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Adres HTTPS") })
    TextButton(enabled = !busy && address.isNotBlank(), onClick = { web(address) }) { Text("Pobierz stronę przez internet") }
    Text("SSML w tekście <speak> • voice, lang (xml:lang dla pl w Multi8), prosody (rate, pitch, volume), break, sub, emphasis, s, p, say-as characters/digits/date/telephone. Nagłówki Rozdział, Chapter, Część lub # wyznaczają rozdziały MP3.")
    ReaderChoice("Wyłącznik", style.timer.toString(), listOf(0, 5, 15, 30, 45, 60).associate {
        it.toString() to if (it == 0) "Wyłączony" else "$it min"
    }) { update(style.copy(timer = it.toInt())) }
    Row { Checkbox(checked = style.resume, onCheckedChange = { context.getSharedPreferences("reader_voice", 0).edit().putBoolean("resume", it).apply(); update(style.copy(resume = it)) }); Text("Wznów od zapamiętanego fragmentu") }
    Row { Checkbox(checked = style.medicine, onCheckedChange = { update(style.copy(medicine = it)) }); Text("Terminologia medyczna i łacińska") }
    if (clone) {
        Text("Tempo • ${(style.rate * 100).toInt()}%")
        Slider(value = style.rate, onValueChange = { update(style.copy(rate = it)) }, valueRange = .5f..2f)
        Text("Zmienność barwy • ${(style.piperNoise * 100).toInt()}%")
        Slider(value = style.piperNoise, onValueChange = { update(style.copy(piperNoise = it)) }, valueRange = 0f..1.2f)
        Text("Zmienność rytmu • ${(style.piperRhythm * 100).toInt()}%")
        Slider(value = style.piperRhythm, onValueChange = { update(style.copy(piperRhythm = it)) }, valueRange = 0f..1.2f)
        Text("Ekspresja Piper • ${(style.emotion*100).toInt()}%")
        Slider(value = style.emotion, enabled = !busy, onValueChange = { update(style.copy(emotion = it)) }, valueRange = .1f..1f)
        Text("50% zachowuje ustawioną zmienność rytmu i barwy. Wyższe wartości ją zwiększają.")
        Text("Udział dopasowanej mieszanki • ${(style.piperBlend * 100).toInt()}%")
        Slider(value = style.piperBlend, onValueChange = { update(style.copy(piperBlend = it)) }, valueRange = 0f..1f)
        Text("Głośność • ${style.gain} dB")
        Slider(value = style.gain.toFloat(), onValueChange = { update(style.copy(gain = it.toInt())) }, valueRange = -18f..6f)
        val backends = runCatching { Multi8.backends() }.getOrDefault(listOf("CPU"))
        ReaderChoice("Akceleracja Piper", style.backend,
            mapOf("AUTO" to "AUTO • najszybszy zmierzony", "CPU" to "CPU") +
                backends.filter { it != "CPU" }.associateWith {
                    when (it) {
                        "NNAPI" -> "NNAPI • sprzętowy"
                        "NNAPI_FP16" -> "NNAPI • FP16"
                        "XNNPACK" -> "XNNPACK • CPU"
                        else -> QnnHtp.labels[it] ?: it
                    }
                }) { update(style.copy(backend = it)) }
        Text("AUTO przy pierwszym odczycie mierzy dostępne silniki. Pierwszy start może potrwać dłużej. GPU, DSP i NPU zależą od zgodności operatorów. W razie błędu działa CPU.")
        ReaderChoice("Wątki CPU", style.threads.toString(), (1..4).associate { it.toString() to it.toString() }) {
            update(style.copy(threads = it.toInt()))
        }
    }
    // Chatterbox-specific controls intentionally hidden.
    if (false) {
        Row {
            TextButton(onClick = { update(style.copy(emotion = .25f, pitch = -1f, warmth = 1f)) }) { Text("Spokojnie") }
            TextButton(onClick = { update(style.copy(emotion = .5f, pitch = 0f, warmth = 0f)) }) { Text("Neutralnie") }
            TextButton(onClick = { update(style.copy(emotion = .8f, pitch = 1f, warmth = 0f)) }) { Text("Żywo") }
        }
        Row {
            Checkbox(checked = style.intonation, onCheckedChange = { update(style.copy(intonation = it)) })
            Text("Dostosuj ekspresję do znaków ?, ! i …")
        }
        Text("Ekspresja Chatterbox • " + (style.emotion*100).toInt() + "%")
        Slider(value = style.emotion, onValueChange = { update(style.copy(emotion = it)) }, valueRange = 0.1f..1f)
        ReaderChoice("Akceleracja", style.backend, mapOf("PAD" to "Xiaomi Pad 6 • automatycznie", "CPU" to "CPU", "NNAPI" to "NNAPI • eksperymentalna") +
            mapOf("AUTO" to "Automatyczny dobór backendu") +
            (if (ai.onnxruntime.OrtEnvironment.getAvailableProviders().any { it.name == "XNNPACK" }) mapOf("XNNPACK" to "XNNPACK • CPU") else emptyMap()) +
            (if (BuildConfig.QNN_INCLUDED) QnnHtp.labels else emptyMap())) {
            update(style.copy(backend = it))
        }
        if (style.backend == "AUTO") {
            Text("Przy pierwszym odczycie jeden pomiar na dostępny wariant dla kodera i dekodera. Wynik jest zapamiętywany. Może potrwać kilka minut.")
            TextButton(enabled = !busy, onClick = {
                val store = context.getSharedPreferences("reader_voice", 0)
                val editor = store.edit()
                store.all.keys.filter { it.startsWith("race-") }.forEach { editor.remove(it) }
                editor.apply()
            }) { Text("Powtórz pomiar przy następnym odczycie") }
        }
        if (style.backend in QnnHtp.backends) Text("Próba QNN dla kodera i dekodera. W razie błędu kolejno NNAPI i CPU. Rejestracja QNN nie potwierdza pracy Hexagon.")
        Text("Tryb Pad 6 próbuje NNAPI dla kodera i dekodera przy dostępnym RAM i niskiej temperaturze. Sterownik wybiera układ. Po błędzie aplikacja wraca do CPU na 2 minuty.")
        val diagnosticPrefs = remember(context) { context.getSharedPreferences("reader_voice", 0) }
        var operatorProfiling by remember(diagnosticPrefs) {
            mutableStateOf(diagnosticPrefs.getBoolean("operator_profiling", true))
        }
        Row {
            Checkbox(checked = operatorProfiling, enabled = !busy, onCheckedChange = {
                operatorProfiling = it
                diagnosticPrefs.edit().putBoolean("operator_profiling", it).apply()
            })
            Text("Profilowanie operatorów ONNX podczas testu")
        }
        Text("Diagnostyka zwiększa obciążenie podczas testu. Raport pokazuje backendy operatorów, nie potwierdza konkretnego układu GPU lub DSP.")
        ReaderChoice("Wątki CPU", style.threads.toString(), (1..4).associate { it.toString() to it.toString() }) {
            update(style.copy(threads = it.toInt()))
        }
    }
    VoiceMasteringPanel(style.mastering, busy) { update(style.copy(mastering = it)) }
    Text("Efekty dla Piper, odczytu 92 kHz i eksportu")
    Text("Wysokość • " + style.pitch.toInt() + " półtonów")
    Slider(value = style.pitch, onValueChange = { update(style.copy(pitch = it)) }, valueRange = -4f..4f, steps = 7)
    Text("Barwa • od jasnej do ciepłej")
    Slider(value = style.warmth, onValueChange = { update(style.copy(warmth = it)) }, valueRange = -4f..4f)
    Text("Pauza między fragmentami • " + style.pause + " ms")
    Slider(value = style.pause.toFloat(), onValueChange = { update(style.copy(pause = it.toInt())) }, valueRange = 0f..1200f)
    Text("Minimalny oddech po zdaniu • " + style.breath + " ms")
    Slider(value = style.breath.toFloat(), onValueChange = { update(style.copy(breath = it.toInt())) }, valueRange = 0f..1600f)
    Row { Checkbox(checked = style.neural, onCheckedChange = { update(style.copy(neural = it)) }); Text("Neuronowe odszumianie RNNoise") }
    TextButton(onClick = { context.saveStyle(style); show = false }) { Text("Zapisz brzmienie także dla TTS Androida") }
    TextButton(onClick = { update(ReaderStyle(slot = style.slot)) }) { Text("Przywróć ustawienia naturalne") }
}

@Composable
internal fun VoiceMasteringPanel(value: VoiceMastering, busy: Boolean, change: (VoiceMastering) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text("Korektor parametryczny i mastering mowy" + if (open) " ▴" else " ▾") }
    if (!open) return
    Text("Korektor 6-pasmowy (dB). Ustawienie 0 dB pozostawia dane pasmo bez zmian.")
    Row {
        TextButton(enabled = !busy, onClick = { change(VoiceMastering()) }) { Text("Neutralny") }
        TextButton(enabled = !busy, onClick = { change(VoiceMastering.narration) }) { Text("Audiobook") }
        TextButton(enabled = !busy, onClick = { change(VoiceMastering.clarity) }) { Text("Wyraźny") }
    }
    TextButton(enabled = !busy, onClick = { change(VoiceMastering.warm) }) { Text("Ciepły / radiowy") }
    MasteringBand("100 Hz • głębia", value.bass, busy) { change(value.copy(bass = it)) }
    MasteringBand("220 Hz • pełnia", value.body, busy) { change(value.copy(body = it)) }
    MasteringBand("500 Hz • dudnienie", value.boxiness, busy) { change(value.copy(boxiness = it)) }
    MasteringBand("1,2 kHz • nosowość", value.mid, busy) { change(value.copy(mid = it)) }
    MasteringBand("3,2 kHz • czytelność", value.presence, busy) { change(value.copy(presence = it)) }
    MasteringBand("7,8 kHz • blask", value.air, busy) { change(value.copy(air = it)) }
    Text("Filtr dolnych częstotliwości • " + if (value.highpass == 0) "wyłączony" else "${value.highpass} Hz")
    Slider(value = value.highpass.toFloat().coerceIn(0f,150f), enabled = !busy,
        onValueChange = { change(value.copy(highpass = if (it < 35f) 0 else it.toInt())) }, valueRange = 0f..150f)
    Text("Kompresja dynamiki • ${(value.compression * 100).toInt()}%")
    Slider(value = value.compression, enabled = !busy, onValueChange = { change(value.copy(compression = it)) }, valueRange = 0f..1f)
    Text("Redukcja sybilantów (de-esser) • ${(value.deess * 100).toInt()}%")
    Slider(value = value.deess, enabled = !busy, onValueChange = { change(value.copy(deess = it)) }, valueRange = 0f..1f)
    Row {
        Checkbox(checked = value.limiter, enabled = !busy, onCheckedChange = { change(value.copy(limiter = it)) })
        Text("Limiter szczytów −1 dBFS")
    }
    Text("Presety są punktem wyjścia. Unikaj nadmiernego wzmacniania pasm. EQ i efekty nie zmieniają wyuczonej mieszanki głosów.")
}

@Composable
private fun MasteringBand(label: String, gain: Float, busy: Boolean, change: (Float) -> Unit) {
    Text(label + " • " + String.format(java.util.Locale.forLanguageTag("pl"), "%+.1f dB", gain))
    Slider(value = gain.coerceIn(-9f, 9f), enabled = !busy, onValueChange = change, valueRange = -9f..9f, steps = 35)
}

@Composable
private fun CastControls(style: ReaderStyle, change: (ReaderStyle) -> Unit, currentName: String) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("reader_voice", 0) }
    var expanded by remember { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) { Text("Obsada dialogu • " + style.cast.size) }
    if (!expanded) return
    Text("Zaznacz zapisane głosy w kolejności rozmowy. Wiersze z myślnikiem będą czytane na zmianę. Profil Anna obsłuży „Anna: Dzień dobry!” oraz „— Dzień dobry! — powiedziała Anna.”. Dopowiedzenie czyta narrator. W SSML działa też <voice name=\"Anna\">.")
    for (slot in 0..7) {
        if (!LocalPolishVoice.hasVoice(context, slot)) continue
        val title = (if (slot == style.slot) currentName else prefs.getString("voiceName-$slot", "").orEmpty())
            .trim().ifBlank { "Głos " + (slot + 1) }
        val key = title.lowercase()
        val checked = style.cast[key] == slot
        Row {
            Checkbox(checked = checked, enabled = checked || key !in style.cast, onCheckedChange = {
                change(style.copy(dialogue = -1, cast = if (it) style.cast + (key to slot) else style.cast - key))
            })
            Text(title + if (checked) " • " + (style.cast.keys.indexOf(key)+1) else "")
        }
    }
    Text("Obsada działa w aplikacji podczas tej sesji. Android korzysta wyłącznie z udostępnionego narratora.")
}

@Composable
private fun VoiceProbe(style: ReaderStyle, language: String, studioEnabled: Boolean, enabled: Boolean, busy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var probe by remember { mutableStateOf<Job?>(null) }
    var report by remember(style.slot, language) { mutableStateOf("") }
    var seconds by remember { mutableStateOf(0) }
    LaunchedEffect(probe) {
        val start = android.os.SystemClock.elapsedRealtime()
        while (probe != null) {
            seconds = ((android.os.SystemClock.elapsedRealtime() - start) / 1000).toInt()
            delay(500)
        }
    }
    var useSettings by remember(style.backend) { mutableStateOf(true) }
    var studioReport by remember { mutableStateOf("") }
    if (probe == null) {
        TextButton(enabled = enabled, onClick = {
            busy(true)
            seconds = 0
            report = "Odtwarzanie zapisanego nagrania"
            probe = scope.launch {
                try {
                    LocalPolishVoice.playReference(context, style.slot)
                    report = "Odtworzono próbkę źródłową bez syntezy"
                } catch (e: CancellationException) { report = "Odsłuch przerwany"; throw e }
                catch (e: Exception) { report = e.message ?: "Błąd odsłuchu" }
                finally { busy(false); probe = null }
            }
        }) { Text("Odsłuchaj oryginalną próbkę bez AI") }
        if (style.backend != "CPU") {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = useSettings, onCheckedChange = { useSettings = it })
                Text("Testuj z ustawieniem lektora • ${style.backend}")
            }
            if (useSettings && style.backend == "AUTO") Text("Pierwszy pomiar AUTO może potrwać kilka minut.")
        }
        val testBackend = if (useSettings) style.backend else "CPU"
        OutlinedButton(enabled = enabled, onClick = {
            busy(true)
            seconds = 0
            probe = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try { report = context.readerProbe(style.copy(backend = testBackend), language) { report = it } }
                catch (e: CancellationException) { report = "Test przerwany"; throw e }
                catch (e: Exception) { report = "$report • ${e.javaClass.simpleName} • ${e.message.orEmpty().take(350)}" }
                catch (e: LinkageError) { report = "Nie można uruchomić bibliotek audio lub ONNX" }
                finally { busy(false); probe = null }
            }.takeIf { it.isActive }
        }) { Text("Test Chatterbox • $testBackend") }
        TextButton(enabled = studioEnabled, onClick = {
            busy(true)
            seconds = 0
            studioReport = "Sprawdzanie SoXR…"
            probe = scope.launch {
                try { studioReport = context.readerStudioProbe() }
                catch (e: CancellationException) { studioReport = "Test SoXR przerwany"; throw e }
                catch (e: Exception) { studioReport = "SoXR niedostępny • " + e.message.orEmpty().take(320) + " • odsłuch 24 kHz pozostaje dostępny" }
                finally { busy(false); probe = null }
            }
        }) { Text("Sprawdź SoXR 92 kHz bez syntezy") }
    } else {
        Text("Czas • $seconds s")
        TextButton(onClick = { report = "Przerywanie…"; probe?.cancel() }) { Text("Przerwij test") }
    }
    if (report.isNotBlank()) Text(report)
    if (studioReport.isNotBlank()) Text(studioReport)
    Text("Test • jedno słowo w 24 kHz, maks. 48 kroków. Po 6 minutach bez postępu aplikacja żąda przerwania syntezy. Przerwanie kończy osobny proces syntezy testowej. NNAPI i QNN dotyczą analizy nagrania i dekodowania. Generacja tokenów używa CPU lub XNNPACK. Osobny test SoXR działa bez dźwięku.")
}
