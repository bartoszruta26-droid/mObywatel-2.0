// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal data class PiperSource(val engine: String, val voice: String) {
    val speaker get() = voice.substringBefore('|')
    val blend get() = voice.substringAfter('|', "").takeIf { it.isNotBlank() }
        ?.split(',')?.map { it.toDouble() }?.toDoubleArray()

    fun usable(ownPackage: String) = engine.isNotBlank() && engine != ownPackage && voice.isNotBlank()

    companion object {
        fun read(c: Context, slot: Int): PiperSource? {
            val p = c.getSharedPreferences("reader_voice", 0).all
            val engine = p["colorEngine-$slot"] as? String ?: return null
            return PiperSource(engine, p["colorVoice-$slot"] as? String ?: "")
        }

        fun save(c: Context, slot: Int, source: PiperSource?) {
            require(source == null || source.usable(c.packageName))
            c.getSharedPreferences("reader_voice", 0).edit()
                .remove("dsp-$slot").putString("colorEngine-$slot", source?.engine)
                .putString("colorVoice-$slot", source?.voice).apply()
        }
    }

    suspend fun audio(c: Context, text: String): FloatArray = withContext(Dispatchers.IO) {
        check(usable(c.packageName)) { "Wybierz zewnętrzny silnik Piper i głos offline" }
        if (engine == Multi8.ENGINE) return@withContext Multi8.audio(c, text, speaker.toInt(), blend)
        val file = File.createTempFile("piper-source-", ".wav", c.cacheDir)
        try {
            c.withSpeech(engine) { tts ->
                val selected = tts.localVoices().find { it.name == voice && it.locale.language == "pl" }
                check(selected != null && tts.setVoice(selected) == TextToSpeech.SUCCESS &&
                    tts.voice?.name == voice) { "Brak wybranego polskiego głosu offline • $voice" }
                val id = UUID.randomUUID().toString()
                val done = CompletableDeferred<Boolean>()
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(key: String?) {}
                    override fun onDone(key: String?) { if (key == id) done.complete(true) }
                    override fun onError(key: String?) { if (key == id) done.complete(false) }
                    override fun onStop(key: String?, interrupted: Boolean) = onError(key)
                })
                check(tts.synthesizeToFile(text, Bundle(), file, id) == TextToSpeech.SUCCESS &&
                    withTimeoutOrNull(90000L) { done.await() } == true) { "Piper nie utworzył nagrania bazowego" }
            }
            ReaderWave.reference(file, piper = true).also {
                check(it.hasReaderSignal()) { "Głos bazowy zwrócił ciszę" }
            }
        } finally { file.delete() }
    }
}

// Balanced windows with cuts near quiet 10 ms intervals. No source frames are discarded.
internal fun piperWindows(audio: FloatArray): List<IntRange> {
    require(audio.isNotEmpty())
    val result = mutableListOf<IntRange>()
    var start = 0
    while (audio.size - start > 144000) {
        val left = audio.size - start
        val count = (left + 131999) / 132000
        val center = start + left / count
        val cut = (center - 7200..center + 7200 step 240).minByOrNull { pos ->
            var power = 0f
            for (i in pos - 120 until pos + 120) power += audio[i] * audio[i]
            power
        } ?: center
        result.add(start until cut)
        start = cut
    }
    result.add(start until audio.size)
    return result
}

internal fun piperTokenCount(frames: Int, padded: Int, tokens: Int): Int {
    require(frames in 1..padded && tokens > 0) { "Pusty wynik kodera mowy" }
    return ((frames.toLong() * tokens + padded / 2) / padded).toInt().coerceIn(1, tokens)
}
