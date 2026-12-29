// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.os.Bundle
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import kotlinx.coroutines.*
import java.io.File
import java.util.concurrent.atomic.AtomicReference

internal object SystemReader {
    private val current = AtomicReference<Job?>(null)
    fun ready(c: Context) = Multi8.installed(c)
    fun enabled(c: Context) = c.packageManager.getComponentEnabledSetting(
        ComponentName(c, PolishTtsService::class.java)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun configure(c: Context, enable: Boolean) {
        if (enable) check(SystemReader.ready(c)) { "Najpierw pobierz Multi8 High" }
        c.packageManager.setComponentEnabledSetting(ComponentName(c, PolishTtsService::class.java),
            if (enable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP)
        if (!enable) stop()
    }

    fun stop() { current.get()?.cancel() }
    fun begin(job: Job) { current.getAndSet(job)?.cancel() }
    fun finish(job: Job) { current.compareAndSet(job, null) }
}

class PolishTtsDataActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val ready = SystemReader.enabled(this) && SystemReader.ready(this)
        val result = Intent()
        if (intent.action == TextToSpeech.Engine.ACTION_CHECK_TTS_DATA) {
            result.putStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES,
                if (ready) arrayListOf("pol-POL") else arrayListOf<String>())
            result.putStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES,
                if (ready) arrayListOf<String>() else arrayListOf("pol-POL"))
            setResult(if (ready) TextToSpeech.Engine.CHECK_VOICE_DATA_PASS else TextToSpeech.Engine.CHECK_VOICE_DATA_FAIL, result)
        } else {
            result.putExtra("sampleText", "Dzień dobry! Tak brzmi mój polski głos. Spotkajmy się o 08:05.")
            setResult(if (ready) TextToSpeech.LANG_COUNTRY_AVAILABLE else TextToSpeech.LANG_MISSING_DATA, result)
        }
        finish()
    }
}

class PolishTtsService : TextToSpeechService() {
    override fun onGetLanguage() = arrayOf("pol", "POL", "")

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        if (!lang.equals("pol", true) && !lang.equals("pl", true)) return TextToSpeech.LANG_NOT_SUPPORTED
        if (!SystemReader.enabled(this) || !SystemReader.ready(this)) return TextToSpeech.LANG_MISSING_DATA
        return if (country.equals("POL", true) || country.equals("PL", true))
            TextToSpeech.LANG_COUNTRY_AVAILABLE else TextToSpeech.LANG_AVAILABLE
    }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?) =
        onIsLanguageAvailable(lang, country, variant)

    override fun onStop() = SystemReader.stop()

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        val voices = LocalPolishVoice.Session(allowBenchmark = false)
        val session = Job()
        SystemReader.begin(session)
        try {
            if (onIsLanguageAvailable(request.language, request.country, request.variant) < 0) {
                callback.error(TextToSpeech.ERROR_SYNTHESIS)
                return
            }
            val text = request.charSequenceText.toString()
            if (text.isBlank() || text.length > TextToSpeech.getMaxSpeechInputLength()) {
                callback.error(TextToSpeech.ERROR_INVALID_REQUEST)
                return
            }
            // Fixed output format for the entire Android TTS request.
            val outputRate = if (getSharedPreferences("reader_voice", 0).getBoolean("studio", true)) 92000 else Multi8.RATE
            if (callback.start(outputRate, AudioFormat.ENCODING_PCM_16BIT, 1) != TextToSpeech.SUCCESS) return
            val buffer = ByteArray(callback.maxBufferSize.coerceAtMost(8192) and -2)
            check(buffer.isNotEmpty())
            runBlocking(session) {
                val graph = ""
                val style = TtsProsody.apply(this@PolishTtsService,readerStyle())
                val spoken = ReaderSsml.prepare(null,text,style.ssmlMode,style.sentenceGap)
                val parts = ReaderScene.plan(spoken, "pl", multi8Limit(text, style.rate * request.speechRate / 100f), style, true, getSharedPreferences("reader_voice", 0).getString(Pronunciation.KEY, "").orEmpty()).filter { it.isNotBlank() }.iterator()
                val files = java.util.concurrent.ConcurrentLinkedQueue<File>()
                try {
                    coroutineScope {
                        fun prepare(part: String) = async(Dispatchers.IO) {
                            ensureActive()
                            check(SystemReader.enabled(this@PolishTtsService))
                            val wav = File.createTempFile("tts-", ".wav", cacheDir)
                            files.add(wav)
                            val speed = (request.speechRate / 100f).coerceIn(.5f, 2f)
                            val requestPitch = (12.0 * kotlin.math.log2((request.pitch / 100.0).coerceIn(.5, 2.0))).toFloat()
                            val cue = style.forPhrase(part)
                            val phrasing = cue.copy(slot = style.slot, rate = (cue.rate * speed).coerceIn(.5f, 2f),
                                pitch = (cue.pitch + requestPitch).coerceIn(-8f, 8f))
                            LocalPolishVoice.readSelected(this@PolishTtsService, ReaderScript.plain(part), wav, voices, "pl", graph, phrasing)
                            ensureActive()
                            try {
                                shapeVoice(wav, phrasing.copy(rate = 1f), part, outputRate, forceRate = true)
                            } catch (e: LinkageError) {
                                if (outputRate != Multi8.RATE) throw e
                            }
                            wav
                        }
                        var pending = if (parts.hasNext()) prepare(parts.next()) else null
                        while (pending != null) {
                            val wav = pending.await()
                            pending = if (parts.hasNext()) prepare(parts.next()) else null
                            try {
                                val (format, offset) = ReaderWave.header(wav)
                                check(format.rate == outputRate && format.bits == 16 && format.channels == 1)
                                java.io.RandomAccessFile(wav, "r").use { input ->
                                    input.seek(offset)
                                    var remaining = format.frames * 2
                                    while (remaining > 0) {
                                        ensureActive()
                                        val n = minOf(remaining, buffer.size.toLong()).toInt()
                                        input.readFully(buffer, 0, n)
                                        if (callback.audioAvailable(buffer, 0, n) != TextToSpeech.SUCCESS)
                                            throw CancellationException("Android TTS stopped accepting audio")
                                        remaining -= n
                                    }
                                }
                            } finally {
                                if (wav.delete()) files.remove(wav)
                            }
                        }
                    }
                } finally {
                    files.forEach { it.delete() }
                }
            }
        } catch (_: CancellationException) {
            callback.error()
        } catch (e: Exception) {
            LocalPolishVoice.diagnostic.value = "TTS Android • błąd syntezy: " + e.javaClass.simpleName
            callback.error(TextToSpeech.ERROR_SYNTHESIS)
        } catch (_: LinkageError) {
            callback.error(TextToSpeech.ERROR_SYNTHESIS)
        } finally {
            SystemReader.finish(session)
            session.cancel()
            try { voices.close() } finally { callback.done() }
        }
    }
}
