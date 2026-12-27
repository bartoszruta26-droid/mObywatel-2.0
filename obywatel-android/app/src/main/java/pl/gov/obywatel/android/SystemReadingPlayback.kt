// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import kotlinx.coroutines.*
import pl.gov.obywatel.android.ai.tts.domain.TtsTextSegmenter
import java.util.UUID
import pl.gov.obywatel.android.ai.tts.domain.TtsProsodyPlan
import pl.gov.obywatel.android.ai.tts.domain.TtsReadingPlanner

private fun isLocalPolishVoice(voice: Voice): Boolean =
    voice.locale.language == "pl" && !voice.isNetworkConnectionRequired &&
        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty()

internal fun chooseLocalPolishVoice(voices: Set<Voice>): Voice? =
    voices.filter(::isLocalPolishVoice).sortedWith(
        compareByDescending<Voice> { it.locale.country == "PL" }
            .thenByDescending { it.quality }.thenBy { it.name }
    ).firstOrNull()

private class ReadingPlaybackFailure(val userMessage: String) : Exception()

/** Explicit foreground playback via the installed Android service, not the bundled AI model. */
internal suspend fun readWithAndroidTts(
    context: Context,
    text: String,
    rate: Float = 1f,
    progress: (Int, Int) -> Unit,
    plan: TtsProsodyPlan? = null,
    pitch: Float = 1f,
    preferred: String? = null
) = withContext(Dispatchers.Main.immediate) {
    val limit = minOf(TtsTextSegmenter.DEFAULT_MAX_CODE_POINTS, TextToSpeech.getMaxSpeechInputLength() / 2)
    val segments = withContext(Dispatchers.Default) { readingPhrases(text, plan, rate, pitch, limit) }
    require(segments.isNotEmpty())
    ensureActive()
    val initialized = CompletableDeferred<Int>()
    val engine = TextToSpeech(context.applicationContext) { initialized.complete(it) }
    try {
        if (withTimeoutOrNull(10_000) { initialized.await() } != TextToSpeech.SUCCESS) {
            throw ReadingPlaybackFailure("Nie udało się uruchomić systemowego silnika mowy.")
        }
        val voices = engine.voices.orEmpty()
        val voice = (if (preferred == null) chooseLocalPolishVoice(voices)
            else voices.firstOrNull { it.name == preferred && isLocalPolishVoice(it) })
            ?: throw ReadingPlaybackFailure("Brak wybranego polskiego głosu offline. Sprawdź listę głosów lub wybierz tryb automatyczny.")
        if (engine.setVoice(voice) != TextToSpeech.SUCCESS) {
            throw ReadingPlaybackFailure("Nie udało się wybrać polskiego głosu.")
        }
        val pending = java.util.concurrent.ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
        val listener = object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) { utteranceId?.let { pending[it]?.complete(true) } }
            override fun onError(utteranceId: String?) { utteranceId?.let { pending[it]?.complete(false) } }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { onError(utteranceId) }
        }
        if (engine.setOnUtteranceProgressListener(listener) != TextToSpeech.SUCCESS)
            throw ReadingPlaybackFailure("Nie można obserwować odczytu.")
        fun enqueue(index: Int): String {
            val part = segments[index]
            val active = engine.voice
            if (active == null || active.name != voice.name || !isLocalPolishVoice(active))
                throw ReadingPlaybackFailure("Silnik nie potwierdził lokalnego głosu.")
            if (engine.setSpeechRate(part.rate) != TextToSpeech.SUCCESS)
                throw ReadingPlaybackFailure("Nie udało się ustawić tempa.")
            if (engine.setPitch(part.pitch) != TextToSpeech.SUCCESS && pitch != 1f)
                throw ReadingPlaybackFailure("Ten silnik nie obsługuje zmiany wysokości. Przywróć 100%.")
            val id = UUID.randomUUID().toString()
            pending[id] = CompletableDeferred()
            if (engine.speak(part.text, TextToSpeech.QUEUE_ADD, null, id) != TextToSpeech.SUCCESS)
                throw ReadingPlaybackFailure("Silnik odrzucił fragment tekstu.")
            if (index < segments.lastIndex && part.gapMs > 0)
                engine.playSilentUtterance(part.gapMs, TextToSpeech.QUEUE_ADD, "pause-$id")
            return id
        }
        ensureActive()
        var id = enqueue(0)
        for (index in segments.indices) {
            ensureActive()
            progress(index + 1, segments.size)
            val next = if (index < segments.lastIndex) enqueue(index + 1) else null
            if (withTimeoutOrNull(120_000) { pending.getValue(id).await() } != true)
                throw ReadingPlaybackFailure("Systemowy odczyt nie został ukończony.")
            pending.remove(id)
            if (next != null) id = next
        }
    } finally {
        runCatching { engine.stop() }
        runCatching { engine.shutdown() }
    }
}

private const val SAMPLE = "Dzień dobry! Czy słyszysz różnicę? Za oknem szumią drzewa, a po chwili zapada cisza."

@Composable
internal fun SystemReadingPlayback(text: String, plan: TtsProsodyPlan? = null) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("reader_voice", Context.MODE_PRIVATE) }
    var rate by remember { mutableStateOf(prefs.getFloat("rate", 1f)) }
    var pitch by remember { mutableStateOf(prefs.getFloat("pitch", 1f)) }
    var preferred by remember { mutableStateOf(prefs.getString("voice", null)) }
    var list by remember { mutableStateOf<List<String>>(emptyList()) }
    var notice by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var sample by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Text("Głos polski offline • " + (preferred ?: "automatyczny"))
    TextButton(enabled = !loading, onClick = {
        loading = true
        scope.launch {
            try {
                val ready = CompletableDeferred<Int>()
                val tts = TextToSpeech(context.applicationContext) { ready.complete(it) }
                try {
                    check(withTimeoutOrNull(10000) { ready.await() } == TextToSpeech.SUCCESS)
                    list = tts.voices.orEmpty().filter(::isLocalPolishVoice)
                        .sortedByDescending { it.quality }.map { it.name }
                    notice = if (list.isEmpty()) "Brak zainstalowanych polskich głosów offline." else ""
                } finally { tts.shutdown() }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = "Nie udało się pobrać listy głosów." }
            finally { loading = false }
        }
    }) { Text("Pokaż głosy z aktywnego silnika Androida") }
    if (notice.isNotBlank()) Text(notice)
    list.forEach { name ->
        TextButton(onClick = {
            preferred = name
            prefs.edit().putString("voice",name).apply()
            list = emptyList()
        }) { Text(name) }
    }
    Text("Tempo następnego odczytu: " + (rate * 100).toInt() + "%")
    Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.65f..1.6f,
        onValueChangeFinished = { prefs.edit().putFloat("rate",rate).apply() })
    Text("Wysokość głosu: " + (pitch * 100).toInt() + "%")
    Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.9f..1.1f,
        onValueChangeFinished = { prefs.edit().putFloat("pitch",pitch).apply() })
    TextButton(onClick = {
        rate = 1f
        pitch = 1f
        preferred = null
        list = emptyList()
        prefs.edit().clear().apply()
    }) { Text("Przywróć automatyczny głos i ustawienia 100%") }
    TextButton(onClick = { sample = !sample }) {
        Text(if (sample) "Wróć do pełnego tekstu" else "Wybierz krótką próbkę głosu")
    }
    if (sample) Text(SAMPLE)
    key(sample) {
        val preview = remember(sample) { if (sample) TtsReadingPlanner.plan(SAMPLE).normalization else null }
        SystemReadingPlaybackControls(preview?.text ?: text) { input, progress ->
            readWithAndroidTts(context, input, rate, progress, preview?.prosodyPlan ?: plan, pitch, preferred)
        }
    }
}

@Composable
internal fun SystemReadingPlaybackControls(
    text: String,
    play: suspend (String, (Int, Int) -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var playback by remember { mutableStateOf<Job?>(null) }
    var stopping by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    fun stop() {
        playback?.let {
            stopping = true
            status = "Zatrzymywanie odczytu…"
            it.cancel()
        }
    }

    DisposableEffect(view) {
        val lifecycle = view.findViewTreeLifecycleOwner()?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            playback?.cancel()
        }
    }

    Text("Odczyt przekazuje przygotowany tekst do zainstalowanego silnika Androida. Wybierany jest głos deklarujący pracę bez sieci; aplikacja nie może kontrolować działania zewnętrznego silnika. Nie używaj tej opcji do poufnych danych. Tempo i pauzy uwzględniają plan czytania. Brzmienie zależy od wybranego silnika.",
        style = MaterialTheme.typography.bodySmall)
    Button(enabled = text.isNotBlank() && playback == null, modifier = Modifier.fillMaxWidth(), onClick = {
        val input = text
        status = "Uruchamianie odczytu…"
        stopping = false
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                play(input) { current, total ->
                    if (!stopping) status = "Odczyt: ${current} z ${total}"
                }
                ensureActive()
                status = "Zakończono odczyt."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: ReadingPlaybackFailure) {
                status = failure.userMessage
            } catch (_: Exception) {
                status = "Nie można odtworzyć tekstu."
            }
        }
        playback = job
        job.invokeOnCompletion { cause ->
            scope.launch {
                if (playback === job) {
                    if (cause is CancellationException) status = "Odczyt przerwany."
                    playback = null
                    stopping = false
                }
            }
        }
        job.start()
    }) { Text("Czytaj głosem Androida") }
    if (playback != null) {
        TextButton(enabled = !stopping, onClick = { stop() }) { Text("Zatrzymaj odczyt") }
    }
    AiToolOperationStatus(status)
}
