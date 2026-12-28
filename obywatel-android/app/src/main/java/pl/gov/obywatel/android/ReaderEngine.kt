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
    val source: String, val target: String, val speed: Float)

internal enum class AudioExport(val codec: String, val mime: String) {
    WAV("pcm_s16le", "audio/wav"), MP3("libmp3lame", "audio/mpeg"),
    FLAC("flac", "audio/flac"), AAC("aac", "audio/aac"), OGG("libvorbis", "audio/ogg")
}

internal fun speechParts(input: String): List<String> {
    val result = mutableListOf<String>()
    var start = 0
    while (start < input.length) {
        var end = minOf(start + 450, input.length)
        if (end < input.length) {
            val split = (end - 1 downTo start + 180).firstOrNull { input[it] in ".!?\n" }
                ?: (end - 1 downTo start + 180).firstOrNull { input[it].isWhitespace() }
            if (split != null) end = split + 1
            else if (input[end - 1].isHighSurrogate()) end--
        }
        result.add(input.substring(start, end))
        start = end
    }
    return result
}

internal suspend fun ReadingJob.prepare(): Pair<String, List<String>> {
    val detected = source.ifEmpty {
        val identifier = LanguageIdentification.getClient()
        try { identifier.identifyLanguage(text.take(1000)).await() }
        finally { identifier.close() }
    }
    val parts = speechParts(text).filter { it.isNotBlank() }
    check(parts.isNotEmpty()) { "Brak tekstu" }
    if (target.isEmpty() || detected == target)
        return (if (detected == "und") "pl" else detected) to parts
    val from = TranslateLanguage.fromLanguageTag(detected) ?: error("Wybierz język źródłowy")
    val client = Translation.getClient(TranslatorOptions.Builder()
        .setSourceLanguage(from).setTargetLanguage(target).build())
    try {
        client.downloadModelIfNeeded().await()
        return target to parts.flatMap { speechParts(client.translate(it).await()) }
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
}.sortedBy { it.name }

internal suspend fun Context.renderSpeech(job: ReadingJob, folder: File? = null,
    prepared: Pair<String, List<String>>? = null, start: Int = 0,
    before: suspend (Int, Int, String) -> Unit) {
    val (lang, parts) = prepared ?: job.prepare()
    withSpeech(job.engine) { speech ->
        val locale = Locale.forLanguageTag(lang)
        val options = speech.localVoices().filter { it.locale.language == locale.language }
        val selected = if (job.voice.isEmpty()) options.firstOrNull { it.locale == locale }
            ?: options.firstOrNull() else options.find { it.name == job.voice }
        check(selected != null && speech.setVoice(selected) == TextToSpeech.SUCCESS) {
            "Brak lokalnego głosu dla $lang. Zmień głos lub silnik."
        }
        speech.setSpeechRate(job.speed)
        parts.forEachIndexed { index, part ->
            if (index < start) return@forEachIndexed
            before(index, parts.size, lang)
            val id = UUID.randomUUID().toString()
            val done = CompletableDeferred<Boolean>()
            speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(key: String?) {}
                override fun onDone(key: String?) { if (key == id) done.complete(true) }
                override fun onError(key: String?) { if (key == id) done.complete(false) }
                override fun onStop(key: String?, interrupted: Boolean) = onError(key)
            })
            val result = if (folder == null) speech.speak(part, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
                else speech.synthesizeToFile(part, Bundle(), File(folder, "$index.wav"), id)
            check(result == TextToSpeech.SUCCESS && withTimeoutOrNull(180000) { done.await() } == true) {
                "Silnik przerwał syntezę"
            }
        }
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
            val session = FFmpegKit.executeWithArguments(arrayOf("-nostdin", "-y", "-f", "concat",
                "-i", manifest.absolutePath, "-vn", "-ar", "44100", "-c:a", format.codec, output.absolutePath))
            check(ReturnCode.isSuccess(session.returnCode) && output.length() > 0) { "Błąd kodowania $format" }
            ensureActive()
            checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { stream ->
                output.inputStream().use { check(it.copyTo(stream) == output.length()) }
            }
        }
    } finally { withContext(NonCancellable + Dispatchers.IO) { dir.deleteRecursively() } }
}
