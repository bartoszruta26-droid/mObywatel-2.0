// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.*
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Locale
import java.util.UUID

internal data class ReadingJob(val text: String, val engine: String, val voice: String,
    val source: String, val target: String, val speed: Float, val highQuality: Boolean = true,
    val personalVoice: Boolean = false, val normalizePolish: Boolean = true, val dictionary: String = "", val style: ReaderStyle = ReaderStyle(), val calibration: Boolean = false)

internal enum class AudioExport(val codec: String, val mime: String) {
    WAV("pcm_s24le", "audio/wav"), MP3("libmp3lame", "audio/mpeg"),
    FLAC("flac", "audio/flac"), AAC("aac", "audio/aac"), OGG("libvorbis", "audio/ogg")
}

private val readerAbbreviations = setOf("np", "prof", "dr", "mgr", "ul", "nr", "godz", "ok", "tj", "itd", "m.in")

private fun String.readerBoundary(i: Int): Boolean {
    if (this[i] == '\n') return true
    if (this[i] !in ".!?…" || getOrNull(i + 1)?.isWhitespace() == false) return false
    if (this[i] != '.') return true
    val token = substring(maxOf(0, i - 6), i).takeLastWhile { it.isLetter() || it == '.' }
    return token.length != 1 && token.lowercase() !in readerAbbreviations
}

// Deterministic boundaries keep bookmarks valid when load changes between sessions.
internal fun multi8Limit(text: String, speed: Float): Int {
    val size = when {
        text.length <= 120 -> 120
        text.length < 480 -> 152
        else -> 208
    }
    val dense = text.count { it.isDigit() || it in ",;:" } > text.length / 8
    return ((size - if (dense) 40 else 0) * speed.coerceIn(.65f,1.15f)).toInt().coerceIn(80,224)
}

internal fun speechParts(input: String, limit: Int = 450): List<String> {
    val result = mutableListOf<String>()
    var start = 0
    while (start < input.length) {
        var end = minOf(start + limit, input.length)
        if (end < input.length) {
            val candidates = end - 1 downTo start + (limit * 2 / 5)
            val split = candidates.firstOrNull { input.readerBoundary(it) }
                ?: candidates.firstOrNull { input[it] in ",;:—" && input[it + 1].isWhitespace() }
                ?: candidates.firstOrNull { input[it].isWhitespace() }
            if (split != null) end = split + 1
            else if (input[end - 1].isHighSurrogate()) end--
        }
        result.add(input.substring(start, end))
        start = end
    }
    return result
}

internal suspend fun ReadingJob.prepare(readerContext: Context? = null): Pair<String, List<String>> {
    val detected = source.ifEmpty {
        val identifier = LanguageIdentification.getClient()
        try { identifier.identifyLanguage(text.take(1000)).await() }
        finally { identifier.close() }
    }
    suspend fun partsFor(value: String, language: String) = withContext(Dispatchers.Default) {
        val spoken = if (personalVoice && language=="pl") ReaderSsml.prepare(readerContext,value,style.ssmlMode,style.sentenceGap) else value
        ReaderScene.plan(spoken, language, if (personalVoice) multi8Limit(value, style.rate) else 450, style, normalizePolish, dictionary, multilingual = false)
    }
    check(text.isNotBlank()) { "Brak tekstu" }
    if (target.isEmpty() || detected == target) {
        val language = if (detected == "und") "pl" else detected
        return language to partsFor(text, language)
    }
    val parts = speechParts(text).filter { it.isNotBlank() }
    val from = TranslateLanguage.fromLanguageTag(detected) ?: error("Wybierz język źródłowy")
    val client = Translation.getClient(TranslatorOptions.Builder()
        .setSourceLanguage(from).setTargetLanguage(target).build())
    try {
        client.downloadModelIfNeeded().await()
        return target to parts.flatMap { partsFor(client.translate(it).await(), target) }
            .filter { it.isNotBlank() }.also { check(it.isNotEmpty()) }
    } finally { client.close() }
}

internal suspend fun <T> Context.withSpeech(pkg: String, block: suspend (TextToSpeech) -> T): T {
    val ready = CompletableDeferred<Int>()
    val speech = TextToSpeech(applicationContext, { ready.complete(it) }, pkg.ifBlank { null })
    try {
        check(withTimeoutOrNull(20000) { ready.await() } == TextToSpeech.SUCCESS) {
            "Nie można uruchomić silnika mowy"
        }
        check(pkg.isBlank() || speech.engines.any { it.name == pkg }) { "Brak wybranego silnika" }
        return block(speech)
    } finally { speech.stop(); speech.shutdown() }
}

internal fun TextToSpeech.localVoices() = voices.orEmpty().filter {
    !it.isNetworkConnectionRequired && "notInstalled" !in it.features.orEmpty()
}.sortedWith(compareByDescending<android.speech.tts.Voice> { it.quality }.thenBy { it.name })

internal suspend fun Context.renderSpeech(job: ReadingJob, folder: File? = null,
    prepared: Pair<String, List<String>>? = null, start: Int = 0,
    before: suspend (Int, Int, String) -> Unit) {
    val (lang, parts) = prepared ?: job.prepare(this)
    val playback = StudioPlayback()
    if (job.personalVoice) {
        val graph = "" // Models for Chatterbox are not needed during Piper reading.
        val scratch = if (folder == null) File(cacheDir, "voice-" + UUID.randomUUID()).apply { check(mkdir()) } else null
        val session = LocalPolishVoice.Session()
        val stream = PcmReader(job.style.bufferSec)
        val fixed = TtsProsody.apply(this,job.style)
        val workers = Multi8Workers()
        try {
            if (fixed.stockSid != null && folder == null && Multi8.onnxInstalled(this) && !getSharedPreferences(STOCK,0).getBoolean("nativeGGUF",false) && !getSharedPreferences(STOCK,0).contains("mix-${fixed.stockSid}")) workers.open(this,fixed,parts.size-start)
            supervisorScope {
                var flacMode = folder == null && job.highQuality && fixed.soxrEnabled &&
                    (if(fixed.stockSid!=null) getSharedPreferences(STOCK,0).getBoolean("flacMonitor",false)
                    else getSharedPreferences("reader_voice",0).getBoolean("flacPlayback",true))
                val firstTiming = java.util.concurrent.atomic.AtomicReference<String>("")
                suspend fun prepareOne(i: Int, release: () -> Unit): Triple<File, Long, Long> = withContext(Dispatchers.Default) {
                    val started = android.os.SystemClock.elapsedRealtime()
                    var rawMs = 0L
                    val part = parts[i]
                    val file = File(folder ?: scratch!!, "$i.wav")
                    val activeStyle = if (folder == null && fixed.stockSid != null)
                        this@renderSpeech.stockStyle() else fixed
                    val selected = activeStyle.forPhrase(part).copy(slot=activeStyle.slot)
                    try {
                        if (workers.parallel) {
                            check(ReaderScene.language(part,lang) == "pl") { "Multi8 obsługuje język polski" }
                            val pcm = workers.useNext { model ->
                                model.cancellableSpeech(ReaderScript.plain(part),checkNotNull(selected.stockSid),selected)
                            }
                            ensureActive()
                            writeVoiceWave(trimPiperSilence(pcm,Multi8.RATE,selected.sentenceGap),file,Multi8.RATE)
                        } else LocalPolishVoice.readSelected(this@renderSpeech, ReaderScript.plain(part), file, session, ReaderScene.language(part, lang), graph, selected)
                        rawMs=android.os.SystemClock.elapsedRealtime()-started
                        release()
                        ensureActive()
                        val hq = fixed.soxrEnabled && (folder != null || job.highQuality)
                        try {
                            shapeVoice(file, selected.copy(rate = 1f), part,
                                outputRate = if (hq) fixed.soxrRate else Multi8.RATE,
                                forceRate = hq, outputBits = if (folder != null || flacMode) 24 else 16,
                                onTiming = if (i != start || folder != null) null else { effects, resample ->
                                    val report = "synteza $rawMs ms • efekty $effects ms • resampling $resample ms"
                                    firstTiming.set(report)
                                    android.util.Log.i("Multi8Timing",report)
                                })
                        } catch (e: CancellationException) { throw e }
                        catch (e: LinkageError) {
                            if (folder != null || flacMode || !file.isFile || file.length() <= 44) throw e
                            ReaderControl.quality.value = "Odtwarzanie bez efektów • brak FFmpeg"
                        } catch (e: Exception) {
                            if (folder != null || flacMode || !hq || !file.isFile || file.length() <= 44) throw e
                            ReaderControl.quality.value = "Odtwarzanie źródłowe • SoXR lub efekt niedostępny"
                        }
                    } catch (e: LinkageError) { error("Brak lokalnego środowiska syntezy") }
                    catch (e: ai.onnxruntime.OrtException) { error("Błąd ONNX: ${e.message?.take(160)}") }
                    Triple(file,android.os.SystemClock.elapsedRealtime() - started,rawMs)
                }
                if (flacMode) {
                    var announced = false
                    try {
                        supervisorScope {
                            val queue = Multi8Lookahead.staged(this, workers.parallel, ::prepareOne)
                            val ahead = if (workers.parallel) 3 else 2
                            try {
                                playMulti8Flac(checkNotNull(scratch), flacBlocks(start,parts.size,job.style.bufferSec),
                                    if (workers.parallel) "CPU ${(fixed.threads+1)/2} + ${fixed.threads/2}" else "1 sesja", fixed.soxrRate, fixed.soxrBits,
                                    { i ->
                                        queue.fill(i,parts.size,ahead)
                                        val file = queue.take(i).await().first
                                        queue.fill(i+1,parts.size,ahead)
                                        file
                                    }) { i ->
                                    before(i, parts.size, ReaderScene.language(parts[i], lang))
                                    if (i == start && firstTiming.get().isNotEmpty())
                                        ReaderControl.quality.value += " • " + firstTiming.get()
                                    announced = true
                                }
                            } finally { queue.cancel() }
                        }
                        return@supervisorScope
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) {
                        if (announced) throw e
                        currentCoroutineContext().ensureActive()
                        flacMode = false
                        ReaderControl.quality.value = "Nie udało się przygotować FLAC • przejście na PCM"
                    } catch (e: LinkageError) {
                        if (announced) throw e
                        flacMode = false
                    }
                }
                val pending = Multi8Lookahead.staged(this, workers.parallel, ::prepareOne)
                if (folder==null) {
                    val ram=android.app.ActivityManager.MemoryInfo()
                    this@renderSpeech.getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(ram)
                    if(!ram.lowMemory && ram.availMem>ram.threshold+350000000L)
                        pending.fill(start,parts.size,if(workers.parallel) 3 else 2)
                }
                try {
                for (i in start until parts.size) {
                    val language = ReaderScene.language(parts[i], lang)
                    if (folder != null) before(i, parts.size, language)
                    val item = pending.take(i)
                    while (!item.isCompleted && stream.hasMarkers()) {
                        stream.notifyPlayed()
                        withTimeoutOrNull(16L) { item.join() }
                    }
                    val (current, elapsedMs, rawMs) = try { item.await() }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { stream.drain(); throw e }
                    if (folder == null) {
                        val ram = android.app.ActivityManager.MemoryInfo()
                        this@renderSpeech.getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(ram)
                        val depth = when {
                            ram.lowMemory -> 0
                            ram.availMem <= ram.threshold + 350000000L -> 1
                            else -> job.style.bufferSec.coerceIn(2, 3)
                        }
                        pending.fill(i + 1, parts.size, depth)
                        val info = ReaderWave.read(current)
                        if (i == start && depth > 0 && info.seconds < job.style.bufferSec &&
                            (job.style.lastRtf >= .85f || elapsedMs >= info.seconds * 850)) {
                            // Cap extra startup latency. A failed next item is reported only at its turn.
                            withTimeoutOrNull(650L) { pending.prime() }
                        }
                        val rtf = elapsedMs / (1000.0 * info.seconds)
                        if (i > start && rtf.isFinite()) {
                            val p = getSharedPreferences("reader_voice",0)
                            p.edit().putFloat("readerRtf",(.75*p.getFloat("readerRtf",1f)+.25*rtf).toFloat()).apply()
                        }
                        stream.play(current,playback) {
                            before(i, parts.size, language)
                            ReaderControl.quality.value = (when {
                                info.rate == fixed.soxrRate -> "SoXR • ${info.rate} Hz / ${info.bits} bit"
                                job.highQuality -> "Piper • format źródłowy • SoXR/efekty niedostępne"
                                else -> "Piper • ${info.rate / 1000.0} kHz"
                            }) + String.format(Locale.forLanguageTag("pl-PL"), " • RTF z efektami %.2f",
                                elapsedMs / (1000.0 * info.seconds)) +
                                " • " + (if (i == start && firstTiming.get().isNotEmpty()) firstTiming.get()
                                    else "synteza $rawMs ms • obróbka ${elapsedMs-rawMs} ms") +
                                " • niedobory PCM: ${stream.underruns}"
                        }
                        current.delete()
                    }
                }
                stream.drain()
                } finally { pending.cancel(); stream.close() }
            }
        } finally {
            try { workers.close() } finally { try { session.close() } finally { scratch?.deleteRecursively() } }
        }
        return
    }
    withSpeech(job.engine) { speech ->
        val locale = Locale.forLanguageTag(lang)
        val options = speech.localVoices().filter { it.locale.language == locale.language }
        val selected = if (job.voice.isEmpty()) options.firstOrNull { it.locale == locale }
            ?: options.firstOrNull() else options.find { it.name == job.voice }
        check(selected != null && speech.setVoice(selected) == TextToSpeech.SUCCESS) {
            "Brak lokalnego głosu dla $lang. Zmień głos lub silnik."
        }
        check(selected.locale.language == locale.language) { "Wybierz głos dla języka $lang" }
        val ownEngine = job.engine.ifBlank { speech.defaultEngine.orEmpty() } == packageName
        val tone = if (job.calibration || job.voice.isBlank() || ownEngine) null else PiperTone.reference(
            this, PiperTone.key(job.engine.ifBlank { speech.defaultEngine.orEmpty() },job.voice,job.style.slot),job.style.slot)
        speech.setSpeechRate(job.speed)
        parts.forEachIndexed { index, part ->
            if (index < start) return@forEachIndexed
            val id = UUID.randomUUID().toString()
            val done = CompletableDeferred<Int>()
            val activity = java.util.concurrent.atomic.AtomicLong(android.os.SystemClock.elapsedRealtime())
            fun touch(key: String?) {
                if (key == id) activity.set(android.os.SystemClock.elapsedRealtime())
            }
            speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(key: String?) = touch(key)
                override fun onAudioAvailable(key: String?, audio: ByteArray?) = touch(key)
                override fun onDone(key: String?) { if (key == id) done.complete(TextToSpeech.SUCCESS) }
                override fun onError(key: String?) { if (key == id) done.complete(TextToSpeech.ERROR) }
                override fun onError(key: String?, errorCode: Int) { if (key == id) done.complete(errorCode) }
                override fun onStop(key: String?, interrupted: Boolean) = onError(key)
            })
            val phrasing = job.style.forPhrase(part)
            val preview = folder == null && (tone != null || job.highQuality || phrasing.rate != 1f || phrasing.gain != 0 || phrasing.pitch != job.style.pitch)
            if (!preview) before(index, parts.size, lang)
            val file = if (preview) File(cacheDir, "reader-$id.wav") else File(folder, "$index.wav")
            try {
                val result = if (folder == null && !preview) speech.speak(ReaderScript.plain(part), TextToSpeech.QUEUE_FLUSH, Bundle(), id)
                    else speech.synthesizeToFile(ReaderScript.plain(part), Bundle(), file, id)
                check(result == TextToSpeech.SUCCESS) { "Android TTS odrzucił fragment ${index + 1}" }
                val quietLimit = if (ownEngine) 600000L else 180000L
                while (!done.isCompleted) {
                    val remaining = quietLimit - (android.os.SystemClock.elapsedRealtime() - activity.get())
                    check(remaining > 0) { "Android TTS • brak dźwięku przez ${quietLimit / 1000} s, fragment ${index + 1}" }
                    withTimeoutOrNull(remaining) { done.await() }
                }
                val code = done.await()
                check(code == TextToSpeech.SUCCESS) { "Android TTS • błąd $code, fragment ${index + 1}" }
                if (!preview && folder == null) delay((ReaderScript.pauseMs(part) + job.style.pause +
                    if (ReaderScript.plain(part).lastOrNull() in listOf('.', '!', '?', '…')) job.style.breath else 0).toLong())
                if (!job.calibration && folder != null) shapeVoice(file, phrasing, part, MULTI8_HQ_RATE, forceRate=true, outputBits=24, tone=tone)
                else if (!job.calibration && preview) shapeVoice(file, phrasing, part, tone=tone)
                if (preview) playback.play(file) { before(index, parts.size, lang) }
            } finally {
                if (preview) file.delete()
            }
        }
    }
}

internal fun readerEncoding(format: AudioExport, outputRate: Int = 92000, precision: Int? = null, soxr: Boolean = true): Array<String> {
    val rate = when (format) {
        AudioExport.MP3, AudioExport.AAC, AudioExport.OGG -> 48000
        else -> outputRate
    }
    val extras = when (format) {
        AudioExport.FLAC -> arrayOf("-sample_fmt", "s32", "-bits_per_raw_sample", "24")
        AudioExport.MP3 -> arrayOf("-b:a", "320k")
        else -> emptyArray<String>()
    }
    return arrayOf("-af", if(soxr) readerMasteringRateFilter(rate,precision ?: if(rate==92000) 20 else 28) else "aresample=$rate", "-ar", rate.toString(),
        "-c:a", format.codec, *extras)
}

internal class StudioPlayback(private val onStart: (() -> Unit)? = null) {
    private var fallback = false
    suspend fun play(input: File, ready: suspend () -> Unit) {
        var started = false
        if (!fallback) {
            val output = File(input.parentFile, input.nameWithoutExtension + "-92.wav")
            try {
                convertStudio(input, output)
                playFile(output) {
                    ready()
                    started = true
                    ReaderControl.quality.value = "SoXR HQ • 92 kHz"
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (started) throw e
                fallback = true
            } finally { output.delete() }
        }
        currentCoroutineContext().ensureActive()
        playFile(input) {
            ready()
            ReaderControl.quality.value = "Format źródłowy • odtwarzanie 92 kHz niedostępne"
        }
    }

    suspend fun playFile(input: File, ready: suspend () -> Unit) {
        val player = android.media.MediaPlayer()
        try {
            val done = CompletableDeferred<Unit>()
            player.setAudioAttributes(android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            player.setOnCompletionListener { done.complete(Unit) }
            val prepared = CompletableDeferred<Boolean>()
            player.setOnErrorListener { _, _, _ ->
                prepared.complete(false)
                done.completeExceptionally(IllegalStateException("Android przerwał odtwarzanie nagrania"))
                true
            }
            player.setOnPreparedListener { prepared.complete(true) }
            player.setDataSource(input.path)
            player.prepareAsync()
            check(withTimeoutOrNull(15000L) { prepared.await() } == true) { "Nie udało się przygotować odtwarzacza audio" }
            ready()
            currentCoroutineContext().ensureActive()
            player.start()
            onStart?.invoke()
            check(withTimeoutOrNull(300000L) { done.await() } != null) { "Przekroczono czas odtwarzania" }
        } finally { player.release() }
    }
}

internal suspend fun convertStudio(input: File, output: File) = withContext(Dispatchers.IO) {
    try {
        val encoding = FFmpegKit.executeWithArguments(arrayOf("-nostdin", "-y", "-i", input.path,
            "-vn", *readerEncoding(AudioExport.WAV), output.path))
        check(ReturnCode.isSuccess(encoding.returnCode) && output.length() > 44) { "Błąd SoXR 92 kHz" }
    } catch (e: LinkageError) {
        val reason = e.cause?.message ?: e.message ?: e.javaClass.simpleName
        throw IllegalStateException("Błąd ładowania FFmpeg • ${android.os.Build.SUPPORTED_ABIS.firstOrNull()} • ${reason.takeLast(220)}", e)
    }
}

internal suspend fun Context.exportSpeech(job: ReadingJob, format: AudioExport, uri: Uri,
    status: (String) -> Unit) {
    val dir = File(cacheDir, "reader-" + UUID.randomUUID())
    check(dir.mkdir())
    try {
        val list = StringBuilder()
        renderSpeech(job, dir) { i, total, lang ->
            status("Synteza $lang • ${i+1}/$total")
            list.append("file '$i.wav'\n")
        }
        status("Kodowanie $format")
        withContext(Dispatchers.IO) {
            val manifest = File(dir, "parts.txt").apply { writeText(list.toString()) }
            val output = File(dir, "reader.${format.name.lowercase()}")
            encodeReaderFiles(manifest,output,format,if(job.style.soxrEnabled) job.style.soxrRate else Multi8.RATE,job.style.soxrBits,job.style.soxrEnabled)
            ensureActive()
            checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { stream ->
                output.inputStream().use { check(it.copyTo(stream) == output.length()) }
            }
        }
    } finally { withContext(NonCancellable + Dispatchers.IO) { dir.deleteRecursively() } }
}
