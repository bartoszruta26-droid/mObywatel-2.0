// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

internal const val STOCK = "piper_multi8_simple"
internal fun ReaderStyle.asStock(sid: Int) = copy(stockSid=sid.coerceIn(0,7),
    backend="PIPER_AUTO", slot=0, dialogue=-1, cast=emptyMap(), dspStrength=0f,
    piperBlend=0f, ssmlMode=if(ssmlMode=="OFF") "OFF" else "LOCAL", neural=false, resume=false, timer=0)

internal fun Context.stockStyle() = readerStyle(STOCK).asStock(
    getSharedPreferences(STOCK,0).getInt("sid",0))

@Composable
internal fun SimpleMulti8Reader(source: String) {
    val c = LocalContext.current
    val p = remember { c.getSharedPreferences(STOCK,0) }
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var text by remember(source) { mutableStateOf(source) }
    var style by remember { mutableStateOf(c.stockStyle()) }
    var hq by remember { mutableStateOf(p.getBoolean("flacMonitor",false)) }
    var ready by remember { mutableStateOf(Multi8.installed(c)) }
    var status by remember { mutableStateOf("") }
    var task by remember { mutableStateOf<Job?>(null) }
    var format by remember { mutableStateOf(AudioExport.FLAC) }
    var pending by remember { mutableStateOf<Pair<ReadingJob,AudioExport>?>(null) }
    var book by remember { mutableStateOf<ReadingJob?>(null) }
    val busy = task != null || pending != null || book != null
    val playing = ReaderControl.status.value.isNotBlank()
    fun update(next: ReaderStyle) {
        style = next
        p.edit().putInt("sid",checkNotNull(next.stockSid)).apply()
        c.saveStyle(next,STOCK)
    }
    fun request() = ReadingJob(text,"","","pl","",1f,style.soxrEnabled,true,true,"",style)
    fun runTask(work: suspend () -> String) {
        if (task != null) return
        task = scope.launch(start=CoroutineStart.LAZY) {
            try { status = work() }
            catch (e: CancellationException) { status="Przerwano"; throw e }
            catch (e: Exception) { status=e.message ?: "Błąd lektora" }
            catch (_: LinkageError) { status="Brak biblioteki audio" }
            finally { task=null }
        }
        task?.start()
    }
    val document = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) runTask {
            val imported=ReaderBooks.read(c,uri)
            text=imported
            "Wczytano ${imported.length} znaków"
        }
    }
    val audiobook = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val snapshot=book
        book=null
        if(uri!=null && snapshot!=null) runTask {
            ReaderBooks.audiobook(c,uri,snapshot) { status=it }
            "Zapisano audiobook"
        }
    }
    val root=remember { java.io.File(c.noBackupFilesDir,"multi8-pl-v1") }
    val parts=listOf(Multi8Native.FRONT,Multi8Native.NAME,Multi8Native.CONFIG)
    var selectedPart by rememberSaveable { mutableStateOf("") }
    var loaded by remember { mutableStateOf(parts.filter { java.io.File(root,it).length()>0 }) }
    val importGguf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val part=selectedPart
        selectedPart=""
        if (uri != null && part in parts) runTask {
            Multi8Native.install(c,uri,part)
            loaded=parts.filter { java.io.File(root,it).length()>0 }
            ready=Multi8.installed(c)
            val complete=Multi8Native.ready(root)
            p.edit().putBoolean("nativeGGUF",complete).apply()
            if(complete) "Komplet GGUF • gotowy do odczytu"
            else "Wczytano $part • pozostało ${parts.size-loaded.size}"
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
        val snapshot = pending
        pending = null
        if (uri != null && snapshot != null) runTask {
            c.exportSpeech(snapshot.first,snapshot.second,uri) { status=it }
            "Zapisano ${snapshot.second}"
        }
    }
    Column {
        OutlinedButton(onClick={ expanded=!expanded }) { Text(if (expanded) "Lektor AI ▴" else "Lektor AI ▾") }
        if (!expanded) return@Column
        Text("Piper Multi8 • polski",style=MaterialTheme.typography.titleMedium)
        if (status.isNotBlank()) Text(status)
        if (task != null) TextButton(onClick={task?.cancel()}) { Text("Przerwij") }
        @Composable fun imports() {
            for(part in parts) {
                OutlinedButton(enabled=!busy && !playing,onClick={
                    selectedPart=part
                    importGguf.launch(arrayOf("*/*"))
                }) { Text((if(part in loaded) "✓ Zmień " else "Wczytaj ")+part) }
            }
            if(Multi8Native.ready(root)) {
                TextButton(enabled=!busy && !playing,onClick={
                    p.edit().putBoolean("nativeGGUF",true).putBoolean("ggufCpu",false).apply()
                    status="Włączono GGUF • Vulkan"
                }) { Text("Włącz GGUF • Vulkan") }
            }
            p.getString("ggufDebug",null)?.let { Text("Ostatni błąd • $it") }
        }
        if (!ready) {
            imports()
            Button(enabled=!busy,onClick={ runTask {
                Multi8.install(c) { status="Pobieranie Multi8 • $it%" }
                ready=Multi8.installed(c)
                "Zainstalowano Multi8"
            } }) { Text("Pobierz Multi8 • 128 MB") }
            return@Column
        }
        OutlinedButton(enabled=!busy && !playing,onClick={ document.launch(arrayOf("*/*")) }) {
            Text("Otwórz książkę lub dokument")
        }
        Text("PDF • TXT • MD • DOC • DOCX • RTF • EPUB",style=MaterialTheme.typography.bodySmall)
        ReaderDetails("Modele GGUF • ${loaded.size}/3") { imports() }
        OutlinedTextField(text,{ text=it },modifier=Modifier.fillMaxWidth(),maxLines=6,
            label={Text("Tekst do czytania")})
        if (text!=source) TextButton(onClick={text=source}) { Text("Przywróć tekst z aplikacji") }
        ReaderChoice("Głos",style.stockSid.toString(),(0..7).associate { "$it" to "Multi8 #$it" }) {
            update(style.asStock(it.toInt()))
        }
        val sid = style.stockSid ?: 0
        val editable = !busy && !playing
        ReaderDetails("Własna barwa • profil #$sid") {
            var mix by remember(sid) { mutableStateOf(multi8Profile(p.getString("mix-$sid",null))
                ?: DoubleArray(8) { if (it==sid) 1.0 else 0.0 }) }
            Text("Ustaw proporcje głosów. Przy zapisie ich suma zostanie przeliczona do 100%.")
            for (i in 0..7) {
                Text("Głos #$i • ${(mix[i]*100).toInt()}")
                Slider(value=mix[i].toFloat(),enabled=editable,onValueChange={ v ->
                    mix=mix.copyOf().also { it[i]=v.toDouble() }
                })
            }
            Button(enabled=editable && mix.sum()>0,onClick={
                val weights = checkNotNull(multi8Profile(mix.joinToString(",")))
                p.edit().putString("mix-$sid",weights.joinToString(",")).apply()
                mix=weights
                status="Zapisano profil #$sid"
            }) { Text("Zapisz proporcje") }
            TextButton(enabled=editable,onClick={
                p.edit().remove("mix-$sid").apply()
                mix=DoubleArray(8) { if (it==sid) 1.0 else 0.0 }
                status="Przywrócono głos #$sid"
            }) { Text("Przywróć oryginał") }
            OutlinedButton(enabled=editable,onClick={ runTask {
                val slot=c.readerStyle().slot
                var fitted: DoubleArray? = null
                val result=LocalPolishVoice.fitMulti8Profile(c,slot,
                    { msg -> scope.launch { status=msg } }, { fitted=it })
                mix=checkNotNull(fitted)
                result.second + " Sprawdź proporcje i zapisz profil #$sid."
            } }) { Text("Dopasuj do nagrań aktywnego profilu lektora") }
        }
        ReaderDetails("Głos systemowy Androida") { AndroidVoiceSwitch(style.stockSid ?: 0) { status=it } }
        fun command(action: String) {
            status=""
            runCatching { ReaderControl.send(c,action,if (action=="play") request() else null) }
                .onFailure { status="Nie można uruchomić odczytu" }
        }
        Row {
            Button(enabled=!busy && text.isNotBlank(),onClick={command("play")}) { Text("Czytaj") }
            TextButton(onClick={command("stop")}) { Text("Stop") }
        }
        if (playing) {
            Row {
                TextButton(onClick={command("pause")}) { Text("Pauza") }
                TextButton(onClick={command("resume")}) { Text("Wznów") }
            }
            Text(ReaderControl.status.value)
            Text(ReaderControl.sentence.value,maxLines=3)
            Text(ReaderControl.quality.value)
            Text("Zmiany obejmą fragmenty, które nie zostały jeszcze przygotowane.")
        }
        SimpleToneSliders(style,::update)
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Switch(checked=style.soxrEnabled,enabled=editable,onCheckedChange={
                update(style.copy(soxrEnabled=it))
            })
            Text(" SoXR")
            Spacer(Modifier.weight(1f))
            Switch(checked=style.ssmlMode!="OFF",enabled=editable,onCheckedChange={
                update(style.copy(ssmlMode=if(it) "LOCAL" else "OFF"))
            })
            Text(" SSML")
        }
        if (style.soxrEnabled) ReaderDetails("Jakość i SoXR • ${style.soxrRate} Hz") {
            Text("Precyzja SoXR • ${style.soxrBits} bit")
            Slider(value=style.soxrBits.toFloat(),valueRange=16f..28f,steps=11,enabled=editable,
                onValueChange={update(style.copy(soxrBits=kotlin.math.round(it).toInt()))})
            Text("Częstotliwość • ${style.soxrRate} Hz")
            Slider(value=readerRates.indexOf(style.soxrRate).coerceAtLeast(0).toFloat(),
                valueRange=0f..readerRates.lastIndex.toFloat(),steps=readerRates.size-2,enabled=editable,
                onValueChange={update(style.copy(soxrRate=readerRates[kotlin.math.round(it).toInt()]))})
            Row {
                Switch(checked=hq,enabled=editable,onCheckedChange={
                    hq=it
                    p.edit().putBoolean("flacMonitor",it).apply()
                })
                Text(" Odsłuch FLAC zamiast PCM")
            }
            Text("WAV i FLAC zachowują wybraną częstotliwość. MP3, AAC i OGG używają 48 kHz.")
        }
        ReaderDetails("Czytanie i odsłuch") {
            ReaderChoice("Czytanie",style.readMode,TtsReadingPlanner.modes) {
                update(style.copy(readMode=it))
            }
            Text("Bufor wyprzedzający • ${style.bufferSec} s")
            Slider(value=style.bufferSec.toFloat(),valueRange=2f..10f,steps=7,enabled=editable,
                onValueChange={update(style.copy(bufferSec=kotlin.math.round(it).toInt()))})
            Multi8Live(style,style.soxrEnabled,!busy,0)
        }
        VoiceMasteringPanel(style.mastering,busy) { update(style.copy(mastering=it)) }
        TextButton(onClick={update(ReaderStyle(threads=style.threads).asStock(style.stockSid ?: 0))}) { Text("Przywróć neutralne brzmienie") }
        ReaderDetails("Wydajność • ${if (p.getBoolean("nativeGGUF",false)) if(p.getBoolean("ggufCpu",false)) "GGUF • CPU" else "GGUF • Vulkan" else Multi8.stockEngine(c) ?: "CPU"}") {
            TextButton(enabled=editable && Multi8.onnxInstalled(c),onClick={
                p.edit().putBoolean("nativeGGUF",false).apply()
                status="Włączono ONNX"
            }) { Text("Używaj ONNX") }
            if (Multi8.onnxInstalled(c)) {
            Text("Przy wolnej pamięci lektor dzieli CPU na dwie grupy. Zmiana liczby wątków obowiązuje od następnego odczytu.")
            Text("Wątki CPU • ${style.threads}")
            Slider(value=style.threads.toFloat(), valueRange=1f..7f, steps=5, enabled=!busy && !playing,
                onValueChange={update(style.copy(threads=kotlin.math.round(it).toInt().coerceIn(1,7)))})
            TextButton(enabled=!busy && !playing,onClick={
                p.edit().putBoolean("nativeGGUF",false).apply()
                Multi8.selectStockCpu(c)
                status="Wybrano CPU • podział wątków zależy od pamięci"
            }) { Text("Użyj CPU i pracy w grupach") }
            Text("Test porównuje CPU, XNNPACK i dostępne warianty NNAPI. Niższy RTF oznacza szybszy odczyt.")
            OutlinedButton(enabled=!busy && !playing,onClick={runTask {
                Multi8.stockBenchmark(c,style) { status=it }
            }}) { Text("Wybierz najszybszy silnik") }
            OutlinedButton(enabled=!busy && !playing,onClick={runTask {
                Multi8.stockBenchmark(c,style,extended=true) { status=it }
            }}) { Text("Pełny test akceleracji") }
            }
            Multi8.stockReport(c)?.let { report -> ReaderDetails("Wyniki i użyte operatory") { Text(report) } }
        }
        Text("Zapis pliku audio",style=MaterialTheme.typography.titleMedium)
        if (!busy) ReaderChoice("Format",format.name,AudioExport.entries.associate { it.name to it.name }) {
            format=AudioExport.valueOf(it)
        }
        Button(enabled=!busy && !playing && text.isNotBlank(),onClick={
            pending=request() to format
            runCatching { save.launch("Lektor.${format.name.lowercase()}") }
                .onFailure { pending=null; status="Brak aplikacji zapisu" }
        }) { Text("Zapisz plik • $format") }
        OutlinedButton(enabled=editable && text.isNotBlank(),onClick={
            book=request()
            runCatching { audiobook.launch("Audiobook.zip") }
                .onFailure { book=null; status="Brak aplikacji zapisu" }
        }) { Text("Zapisz audiobook • rozdziały MP3 w ZIP") }
    }
}

@Composable
private fun SimpleToneSliders(s: ReaderStyle, change:(ReaderStyle)->Unit) {
    @Composable fun control(name:String, v:Float, range:ClosedFloatingPointRange<Float>, set:(Float)->Unit) {
        Text(name+" • "+String.format(java.util.Locale.forLanguageTag("pl"),"%.2f",v))
        Slider(value=v.coerceIn(range),valueRange=range,onValueChange=set)
    }
    control("Tempo",s.rate,.5f..2f) { change(s.copy(rate=it)) }
    control("Ton (półtony)",s.pitch,-4f..4f) { change(s.copy(pitch=it)) }
    control("Barwa • ciepło",s.warmth,-4f..4f) { change(s.copy(warmth=it)) }
    control("Głośność (dB)",s.gain.toFloat(),-18f..6f) { change(s.copy(gain=it.toInt())) }
    ReaderDetails("Ekspresja, rytm i pauzy") {
    control("Ekspresja",s.emotion,.1f..1f) { change(s.copy(emotion=it)) }
    control("Zmienność barwy",s.piperNoise,0f..1.2f) { change(s.copy(piperNoise=it)) }
    control("Zmienność rytmu",s.piperRhythm,0f..1.2f) { change(s.copy(piperRhythm=it)) }
    control("Dodatkowa pauza (ms)",s.sentenceGap.toFloat(),0f..1000f) {
        change(s.copy(sentenceGap=it.toInt()))
    }
    }
}

@Composable
private fun AndroidVoiceSwitch(sid: Int, report: (String) -> Unit) {
    val c = LocalContext.current
    var shared by remember { mutableStateOf(SystemReader.enabled(c)) }
    fun switchTo(value: Boolean) {
        runCatching { SystemReader.configure(c,value) }
            .onFailure { report(it.message ?: "Nie udało się zmienić ustawienia TTS") }
        shared = SystemReader.enabled(c)
    }
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
        Switch(checked=shared,onCheckedChange={ switchTo(it) })
        Text(" Udostępnij głos Multi8 #$sid aplikacjom Androida")
    }
    if (shared) {
        Text("Inne aplikacje mogą generować mowę wybranym głosem fabrycznym. Zmiana głosu działa od następnej wypowiedzi.")
        TextButton(onClick={
            runCatching { c.startActivity(android.content.Intent("com.android.settings.TTS_SETTINGS")) }
                .onFailure { report("W ustawieniach Androida wyszukaj Synteza mowy i wybierz Lektor AI • Piper Multi8 PL.") }
        }) { Text("Wybierz Lektor AI • Piper Multi8 PL w Androidzie") }
    }
}
