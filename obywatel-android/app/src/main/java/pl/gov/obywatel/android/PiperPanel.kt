// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private suspend fun exportTraining(c: Context, uri: Uri, style: ReaderStyle, q: PiperQuality,
    prompts: List<String>, progress: suspend (String) -> Unit): String = withContext(Dispatchers.IO) {
    val source = LocalPolishVoice.withSource(c, style.slot) { it }
    val clips = VoiceTakes.unpack(source)
    val wave = File.createTempFile("piper-", ".wav", c.cacheDir)
    val cache = File.createTempFile("piper-", ".zip", c.cacheDir)
    var samples = 0L
    try {
        ZipOutputStream(cache.outputStream().buffered()).use { zip ->
            fun record(name: String) {
                val format = ReaderWave.read(wave)
                require(format.rate == 24000 && format.bits == 16 && format.channels == 1)
                samples += format.frames
                zip.putNextEntry(ZipEntry(name))
                wave.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            clips.forEachIndexed { index, take ->
                ensureActive()
                writeVoiceWave(take, wave)
                record("real-$index.wav")
            }
            LocalPolishVoice.Session(allowBenchmark = false).use { session ->
                prompts.forEachIndexed { index, text ->
                    ensureActive()
                    progress("Chatterbox • zdanie ${index+1} z ${prompts.size}")
                    LocalPolishVoice.render(c, text, wave, session, style = style)
                    record("synthetic-$index.wav")
                }
            }
            val hash = PiperLibrary.sourceHash(source)
            check(LocalPolishVoice.withSource(c, style.slot) { PiperLibrary.sourceHash(it) } == hash) {
                "Profil zmienił się w czasie eksportu"
            }
            val job = JSONObject().put("version", 1).put("quality", q.name).put("source", hash)
                .put("real", clips.size).put("prompts", org.json.JSONArray(prompts))
            zip.putNextEntry(ZipEntry("job.json"))
            zip.write(job.toString().toByteArray())
            zip.closeEntry()
        }
        ensureActive()
        checkNotNull(c.contentResolver.openOutputStream(uri,"wt")).use { out ->
            cache.inputStream().use { it.copyTo(out) }
        }
        "Zapisano ${clips.size} próbek i ${prompts.size} zdań syntetycznych • ${samples/24000} s. Przenieś pakiet do trenera na komputerze."
    } finally { wave.delete(); cache.delete() }
}

private suspend fun comparePiper(c: Context, style: ReaderStyle, q: PiperQuality): String =
    withContext(Dispatchers.Default) {
        val phrase = "Jutro rano pójdziemy na krótki spacer."
        val file = File.createTempFile("piper-compare", ".wav", c.cacheDir)
        try {
            val start = SystemClock.elapsedRealtime()
            LocalPolishVoice.Session(false).use {
                LocalPolishVoice.render(c, phrase, file, it, style = style)
            }
            val originalMs = SystemClock.elapsedRealtime() - start
            val original = ReaderWave.piperSamples(file)
            val then = SystemClock.elapsedRealtime()
            val fast = PiperLibrary.open(c, style.slot, q).use { it.speak(phrase) }
            val fastMs = SystemClock.elapsedRealtime() - then
            val ref = LocalPolishVoice.withSource(c, style.slot) { VoiceTakes.unpack(it).first() }
            val embedding = LocalPolishVoice.vector(c, ref)
            val a = voiceCosine(embedding, LocalPolishVoice.vector(c, original))
            val b = voiceCosine(embedding, LocalPolishVoice.vector(c, fast))
            String.format(Locale.forLanguageTag("pl-PL"),
                "Jedno zdanie z otwarciem modeli • Chatterbox %d ms, RTF %.2f, podobieństwo %.3f • Piper %d ms, RTF %.2f, podobieństwo %.3f. Kosinus względem pierwszej próbki (−1 do 1).",
                originalMs, originalMs * 24.0 / original.size, a, fastMs, fastMs * 24.0 / fast.size, b)
        } finally { file.delete() }
    }

private fun ReaderWave.Companion.piperSamples(file: File): FloatArray {
    val (info, offset) = header(file)
    require(info.rate == 24000 && info.channels == 1 && info.bits == 16 && info.frames in 1L..2160000L)
    val buffer = java.nio.ByteBuffer.wrap(file.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    buffer.position(offset.toInt())
    return FloatArray(info.frames.toInt()) { buffer.short / 32768f }
}

@Composable
internal fun PiperPanel(style: ReaderStyle, consent: Boolean, shared: Boolean,
    busy: Boolean, setBusy: (Boolean) -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val slot = style.slot
    var expanded by remember { mutableStateOf(false) }
    var quality by remember(slot) { mutableStateOf(PiperLibrary.selected(c, slot) ?: PiperQuality.MEDIUM) }
    var prompt by remember(slot) { mutableStateOf("") }
    var status by remember(slot) { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var confirmed by remember(slot,consent) { mutableStateOf(false) }
    val usable = consent && !busy && !shared && LocalPolishVoice.hasVoice(c,slot)
    val prompts = prompt.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.distinct().toList()
    fun launchTask(block: suspend () -> String) {
        if (!usable || job != null) return
        setBusy(true)
        job = scope.launch {
            try { status = "Przetwarzanie…"; status = block() }
            catch (e: CancellationException) { status = "Przerwano"; throw e }
            catch (e: Exception) { status = e.message ?: "Błąd Pipera" }
            catch (_: LinkageError) { status = "Brak biblioteki syntezy" }
            finally { setBusy(false); job = null }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null && confirmed) launchTask {
            exportTraining(c, uri, style, quality, prompts) { withContext(Dispatchers.Main) { status = it } }
        }
    }
    val install = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) launchTask {
            quality = PiperLibrary.install(c, slot, uri)
            "Próba syntezy udana. Zainstalowano i włączono Piper $quality."
        }
    }
    val active = PiperLibrary.selected(c,slot)
    TextButton(onClick = { expanded = !expanded }) { Text("Opcjonalny trening Piper na komputerze") }
    Text("Profil ${slot+1} • " + (active?.let { "Piper $it" } ?: "Chatterbox"))
    if (!expanded) return
    Text("Trening odbywa się na komputerze. Po imporcie model działa offline. Przy zmianach wyłącz udostępnianie głosu Androidowi i potwierdź zgodę powyżej.")
    if (!busy) ReaderChoice("Jakość", quality.name, PiperQuality.entries.associate {
        it.name to "${it.name} • ${it.hz} Hz" }) { quality = PiperQuality.valueOf(it) }
    Text("High ma większy model niż Medium. Zacznij od kilku godzin nagrań. Same próbki profilu wystarczą do próby eksportu.")
    OutlinedTextField(enabled = !busy, value = prompt, onValueChange = { if (it.length <= 12000) prompt = it },
        label = { Text("Opcjonalne zdania Chatterbox, po jednym w wierszu") })
    TextButton(enabled = !busy, onClick = {
        prompt = listOf("Ścieżka wiodła przez łąkę aż do źródła.", "Proszę przeczytać następny rozdział.",
            "Czy słyszysz szum deszczu za oknem?", "W żółtej filiżance wystygła herbata.",
            "Pociąg przyjechał pięć minut wcześniej.", "Zimą dzieci jeżdżą na łyżwach.").joinToString("\n")
    }) { Text("Wstaw przykładowe zdania") }
    val valid = prompts.size <= 100 && prompts.all { it.length in 3..100 && '|' !in it }
    if (!valid) Text("Do 100 zdań, każde 3–100 znaków bez pionowej kreski.")
    Text("Pakiet zawiera prywatne nagrania z profilu. Zapisuj go tylko w zaufanym miejscu. Dodatkowe zdania mogą generować się wiele minut.")
    Checkbox(checked = confirmed, enabled = usable, onCheckedChange = { confirmed = it })
    Text("Mam zgodę na eksport nagrań i trening tego głosu.")
    OutlinedButton(enabled = usable && confirmed && valid, onClick = { export.launch("piper-${slot+1}-$quality.zip") }) {
        Text("Eksportuj próbki i wygeneruj ${prompts.size} zdań")
    }
    OutlinedButton(enabled = usable, onClick = { install.launch(arrayOf("application/zip","application/octet-stream")) }) {
        Text("Zainstaluj zaufany pakiet z trenera")
    }
    if (PiperLibrary.installed(c,slot,quality)) {
        TextButton(enabled = usable, onClick = { launchTask {
            PiperLibrary.select(c,slot,quality); "Wybrano Piper $quality"
        } }) { Text("Czytaj głosem Piper $quality") }
        TextButton(enabled = usable, onClick = { launchTask { comparePiper(c, style, quality) } }) {
            Text("Porównaj szybkość i podobieństwo z Chatterbox")
        }
    }
    if (active != null) TextButton(enabled = usable, onClick = { launchTask {
        PiperLibrary.select(c,slot,null); "Wybrano Chatterbox"
    } }) { Text("Wróć do Chatterbox") }
    if (job != null) TextButton(onClick = { job?.cancel() }) { Text("Przerwij pracę Pipera") }
    if (status.isNotBlank()) Text(status)
}

@Composable
internal fun PiperColorPanel(slot: Int, consent: Boolean, busy: Boolean, shared: Boolean,
    engines: Map<String, String>, refresh: Int, update: () -> Unit) {
    val c = LocalContext.current
    if (!LocalPolishVoice.hasVoice(c, slot)) return
    val current = PiperSource.read(c, slot)
    if (current?.engine == Multi8.ENGINE) return
    var engine by remember(slot, current) { mutableStateOf(current?.engine.orEmpty()) }
    var voices by remember(engine, refresh) { mutableStateOf(emptyMap<String, String>()) }
    var name by remember(slot, current, engine) { mutableStateOf(current?.takeIf { it.engine == engine }?.voice.orEmpty()) }
    val external = engines.filterKeys { it != c.packageName }
    LaunchedEffect(engine, refresh, external) {
        if (engine in external) {
            try {
                c.withSpeech(engine) { speech ->
                    voices = speech.localVoices().filter { it.locale.language == "pl" }.associate { it.name to it.name }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { voices = emptyMap() }
        }
    }
    Text("Piper z barwą profilu ${slot + 1} • eksperymentalnie")
    Text("Wybierz silnik Androida z głosem Piper offline. Do silnika trafi tekst. Chatterbox użyje nagrań i wektora tego profilu do zmiany barwy na urządzeniu.")
    if (current != null) Text("Aktywny głos bazowy • ${current.voice} (${current.engine})")
    if (shared) {
        Text("Aby zmienić przypisanie, wyłącz udostępnianie głosu Androidowi.")
        return
    }
    ReaderChoice("Silnik dla profilu", engine, mapOf("" to "Wybierz silnik") + external) { engine = it }
    if (voices.isNotEmpty()) {
        ReaderChoice("Polski głos bazowy", name, mapOf("" to "Wybierz głos") + voices) { name = it }
    } else Text("W silniku obsługującym Piper pobierz polski głos, a następnie odśwież listę. Android pokazuje też inne głosy offline.")
    TextButton(enabled = !busy, onClick = update) { Text("Odśwież silniki i głosy") }
    OutlinedButton(enabled = !busy && consent && engine in external && name in voices, onClick = {
        PiperLibrary.select(c, slot, null)
        PiperSource.save(c, slot, PiperSource(engine, name))
        update()
    }) { Text("Zastosuj barwę profilu do głosu bazowego") }
    if (current != null) {
        Text("Wybierz język polski i „Odsłuchaj wybrany głos”. Test Chatterbox sprawdza sam klon.")
        TextButton(enabled = !busy, onClick = {
            PiperSource.save(c, slot, null)
            update()
        }) { Text("Wyłącz zmianę barwy i wróć do Chatterbox") }
    }
}

@Composable
internal fun Multi8Panel(style: ReaderStyle, consent: Boolean, busy: Boolean, shared: Boolean,
    setBusy: (Boolean) -> Unit, refresh: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val slot = style.slot
    val current = Multi8.selected(c, slot)
    val dsp = c.getSharedPreferences("reader_voice",0).contains("dsp-$slot")
    var sid by remember(slot, current) { mutableStateOf(current.speaker) }
    var status by remember(slot) { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val usable = !shared && !busy
    val canFit = usable && consent && LocalPolishVoice.hasVoice(c, slot)
    fun launchTask(block: suspend () -> String) {
        if (!usable || job != null) return
        setBusy(true)
        job = scope.launch(start = CoroutineStart.LAZY) {
            try { status = "Przetwarzanie…"; status = block() }
            catch (e: CancellationException) { status = "Przerwano"; throw e }
            catch (e: Exception) { status = e.message ?: "Błąd Pipera" }
            catch (_: LinkageError) { status = "Brak biblioteki syntezy" }
            finally { setBusy(false); job = null; refresh() }
        }
        job?.start()
    }

    Text("Multi8 High • polski • 8 głosów")
    val debugPrefs = remember(c) { c.getSharedPreferences("reader_voice",0) }
    var errors by remember { mutableStateOf(debugPrefs.getString("multi8Errors","").orEmpty()) }
    DisposableEffect(debugPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key=="multi8Errors") errors=p.getString(key,"").orEmpty()
        }
        debugPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { debugPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    TextButton(enabled=usable, onClick={
        Multi8.resetRoute(c,style.backend)
        status="Przy następnym odczycie ponownie sprawdzę akcelerację."
    }) { Text("Ponów wybór akceleratora") }
    if (errors.isNotBlank()) {
        var showErrors by remember { mutableStateOf(false) }
        TextButton(onClick={ showErrors=!showErrors }) { Text("Debug • błędy akceleracji") }
        if (showErrors) {
            androidx.compose.foundation.text.selection.SelectionContainer { Text(errors) }
            TextButton(onClick={ debugPrefs.edit().remove("multi8Errors").apply() }) { Text("Wyczyść dziennik") }
        }
    }
    Text("Profil ${slot+1} • Multi8 #${current.speaker}${if (current.blend != null) " • dopasowana mieszanka" else if (dsp) " • korekcja DSP" else " • głos bazowy"}")
    if (shared) Text("Przed zmianami wyłącz udostępnianie głosu Androidowi.")
    if (!Multi8.installed(c)) {
        OutlinedButton(enabled = usable, onClick = { launchTask {
            Multi8.install(c) { status = "Pobieranie Multi8 • $it%" }
            "Zainstalowano Multi8. Odsłuchaj głosy od 0 do 7."
        } }) { Text("Pobierz Multi8 High • 128 MB") }
    } else {
        Text("Eksperymentalna polska wymowa. Po pobraniu wszystko działa na urządzeniu.")
        ReaderChoice("Głos Multi8", sid, (0..7).associate { it.toString() to "Multi8 #$it" }) {
            if (usable) sid = it
        }
        TextButton(enabled = usable, onClick = { launchTask {
            val file = File.createTempFile("multi8-", ".wav", c.cacheDir)
            try {
                val wave = Multi8.audioNative(c, Multi8.PHRASE, sid.toInt(), style)
                withContext(Dispatchers.IO) { writeVoiceWave(wave, file, Multi8.RATE) }
                if (c.getSharedPreferences("reader_voice", 0).getBoolean("studio", true)) StudioPlayback().play(file) {}
                else StudioPlayback().playFile(file) {}
                "Odtworzono Multi8 #$sid bez zmiany barwy"
            } finally { file.delete() }
        } }) { Text("Odsłuchaj głos bazowy") }
        Text("Jednorazowa analiza DSP bez enkodera. Wybierz bazę i potwierdź zgodę na użycie próbek.")
        OutlinedButton(enabled = canFit, onClick = { launchTask {
            val base = sid.toInt()
            TtsProsody.fit(c,slot,base)
            "Zapisano profil akustyczny dla Multi8 #$base"
        } }) { Text("Dopasuj barwę do moich nagrań") }
        OutlinedButton(enabled = usable, onClick = {
            Multi8.activate(c, slot, sid.toInt())
            status = "Zapisano Multi8 #$sid"
            refresh()
        }) { Text("Ustaw #$sid jako głos bazowy") }
        TextButton(enabled = usable && ((current.blend == null && !dsp) || consent), onClick = { launchTask {
            val file = File.createTempFile("multi8-fit-", ".wav", c.cacheDir)
            try {
                LocalPolishVoice.Session(false).use { session ->
                    LocalPolishVoice.readSelected(c, Multi8.PHRASE, file, session, "pl", "", style)
                }
                val hq = c.getSharedPreferences("reader_voice", 0).getBoolean("studio", true)
                c.shapeVoice(file, TtsProsody.apply(c,style).copy(rate = 1f), Multi8.PHRASE,
                    outputRate = if (hq) 92000 else Multi8.RATE, forceRate = hq, outputBits = if (hq) 24 else 16)
                StudioPlayback().playFile(file) {}
                "Odtworzono zapisany głos bez uruchamiania Chatterbox"
            } finally { file.delete() }
        } }) { Text("Odsłuchaj dopasowany głos i ustawienia") }
        OutlinedButton(enabled = usable && ((current.blend == null && !dsp) || consent), onClick = { launchTask {
            Multi8.benchmark(c, style) { status = it }
        } }) { Text("Porównaj akceleratory CPU / GPU / DSP / NPU") }
        Text("Pomiar odbywa się na urządzeniu, może potrwać kilka minut; porównuje mediany RTF z trzech prób i nie zmienia silnika odczytu. CPU i XNNPACK są sprawdzane przy 2, 3 i 4 wątkach.")
        c.getSharedPreferences("reader_voice",0).getString("multi8LastReport",null)?.let { Text("Ostatni pomiar • $it") }
        Text("Po dodaniu nagrań ponów dopasowanie. Zapisany głos działa bez enkodera.")

    }
    if (job != null) TextButton(onClick = { job?.cancel() }) { Text("Przerwij pracę Multi8") }
    if (status.isNotBlank()) Text(status)
}


@Composable
internal fun ReadingPlanPanel(style: ReaderStyle, enabled: Boolean, change: (ReaderStyle)->Unit) {
    if (enabled) ReaderChoice("Przygotowanie SSML",style.ssmlMode,ReaderSsml.modes) { change(style.copy(ssmlMode=it)) }
    Text("Aktywny Bielik dobiera tempo i pauzy raz na tekst. Bez niego działają reguły. Systemowy TTS używa reguł, aby skrócić start. Własny SSML pozostaje bez zmian.")
    if (enabled) ReaderChoice("Czytanie",style.readMode,TtsReadingPlanner.modes) { change(style.copy(readMode=it)) }
    Text("Bufor PCM • ${style.bufferSec} s. Długie akapity są dzielone dla ochrony pamięci.")
    Slider(value=style.bufferSec.toFloat(), onValueChange={ change(style.copy(bufferSec=it.toInt())) },
        enabled=enabled, valueRange=2f..10f, steps=7)
    Text("Siła dopasowania DSP • ${(style.dspStrength*100).toInt()}%")
    Slider(value=style.dspStrength,onValueChange={ change(style.copy(dspStrength=it)) },enabled=enabled)
}
