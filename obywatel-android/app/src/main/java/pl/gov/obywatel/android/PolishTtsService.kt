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
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.*
import java.io.File
import java.util.concurrent.atomic.AtomicReference

internal object SystemReader {
    private val current = AtomicReference<Job?>(null)
    fun enabled(c: Context) = c.packageManager.getComponentEnabledSetting(
        ComponentName(c, PolishTtsService::class.java)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun configure(c: Context, enable: Boolean) {
        if (enable) check(LocalPolishVoice.ready(c)) { "Najpierw pobierz modele i dodaj próbkę" }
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
        val ready = SystemReader.enabled(this) && LocalPolishVoice.ready(this)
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
        if (!SystemReader.enabled(this) || !LocalPolishVoice.ready(this)) return TextToSpeech.LANG_MISSING_DATA
        return if (country.equals("POL", true) || country.equals("PL", true))
            TextToSpeech.LANG_COUNTRY_AVAILABLE else TextToSpeech.LANG_AVAILABLE
    }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?) =
        onIsLanguageAvailable(lang, country, variant)

    override fun onStop() = SystemReader.stop()

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        val voices = LocalPolishVoice.Session()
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
            // Android requires one fixed rate for the entire utterance.
            val studio = try {
                runBlocking(session) { this@PolishTtsService.readerStudioProbe() }
                true
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { false }
            catch (_: LinkageError) { false }
            if (callback.start(if (studio) 96000 else 24000, AudioFormat.ENCODING_PCM_16BIT, 1) != TextToSpeech.SUCCESS) return
            val buffer = ByteArray(callback.maxBufferSize.coerceAtMost(8192) and -2)
            check(buffer.isNotEmpty())
            runBlocking(session) {
                val graph = LocalPolishVoice.active(this@PolishTtsService)
                val style = readerStyle()
                for (part in ReaderScene.plan(text, "pl", 110, style, true, getSharedPreferences("reader_voice", 0).getString(Pronunciation.KEY, "").orEmpty())) {
                    ensureActive()
                    if (part.isBlank()) continue
                    check(SystemReader.enabled(this@PolishTtsService))
                    val wav = File.createTempFile("tts-", ".wav", cacheDir)
                    val pcm = File(wav.path + ".pcm")
                    try {
                        val phrasing = style.forPhrase(part)
                        LocalPolishVoice.render(this@PolishTtsService, ReaderScript.plain(part), wav, voices, graph = graph, style = phrasing)
                        ensureActive()
                        if (studio) {
                            shapeVoice(wav, phrasing, part)
                            ensureActive()
                            val tempo = (request.speechRate / 100.0).coerceIn(0.5, 2.0)
                            val filter = (if (tempo == 1.0) "" else "atempo=$tempo,") +
                                "aresample=96000:resampler=soxr:precision=28"
                            val result = FFmpegKit.executeWithArguments(arrayOf("-nostdin","-y","-i",wav.path,
                                "-af",filter,"-ac","1","-f","s16le",pcm.path))
                            check(ReturnCode.isSuccess(result.returnCode) && pcm.length() > 0)
                            }
                        (if (studio) pcm else wav).inputStream().use { input ->
                            // writeVoiceWave always emits PCM16 mono with a 44-byte header.
                            if (!studio) java.io.DataInputStream(input).readFully(ByteArray(44))
                            while (true) {
                                ensureActive()
                                val n = input.read(buffer)
                                if (n < 0) break
                                if (callback.audioAvailable(buffer, 0, n) != TextToSpeech.SUCCESS) return@runBlocking
                            }
                        }
                    } finally { wav.delete(); pcm.delete() }
                }
            }
        } catch (_: CancellationException) {
            callback.error()
        } catch (_: Exception) {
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
