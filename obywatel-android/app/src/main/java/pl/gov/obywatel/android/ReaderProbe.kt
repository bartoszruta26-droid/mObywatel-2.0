// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.os.SystemClock
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import java.util.Locale
import kotlinx.coroutines.*

// Ignore DC offset and isolated clicks. Require at least 10 ms of varying PCM at 24 kHz.
internal fun FloatArray.hasReaderSignal(): Boolean {
    if (size < 240) return false
    var audible = 0
    var baseline = first()
    for (sample in this) {
        if (!sample.isFinite()) return false
        baseline += (sample - baseline) * 0.05f
        if (kotlin.math.abs(sample - baseline) > 0.0001f) audible++
    }
    return audible >= 240
}

internal object ReaderProgress {
    fun anchor(text: String) = UUID.nameUUIDFromBytes(ReaderScript.plain(text).toByteArray()).toString()
    fun locate(parts: List<String>, index: Int, expected: String?): Int {
        if (parts.isEmpty()) return 0
        val safe = index.coerceIn(parts.indices)
        if (expected == null || anchor(parts[safe]) == expected) return safe
        for (delta in 1 until parts.size) {
            if (safe >= delta && anchor(parts[safe-delta]) == expected) return safe-delta
            if (safe+delta < parts.size && anchor(parts[safe+delta]) == expected) return safe+delta
        }
        return safe
    }
}

internal data class ReaderWave(val rate: Int, val bits: Int, val channels: Int, val frames: Long) {
    val seconds get() = frames.toDouble() / rate
    companion object {
        fun read(file: File): ReaderWave = RandomAccessFile(file, "r").use { input ->
            fun shortLE() = java.lang.Short.reverseBytes(input.readShort()).toInt() and 65535
            fun intLE() = Integer.reverseBytes(input.readInt())
            require(input.readInt() == 0x52494646)
            input.skipBytes(4)
            require(input.readInt() == 0x57415645)
            var rate = 0
            var bits = 0
            var channels = 0
            var bytes = 0
            while (input.filePointer + 8 <= input.length()) {
                val kind = input.readInt()
                val size = intLE()
                val end = input.filePointer + size
                require(size >= 0 && end <= input.length()) { "Niepełny plik WAV" }
                when (kind) {
                    0x666d7420 -> {
                        require(size >= 16)
                        val type = shortLE()
                        require(type == 1 || type == 65534)
                        channels = shortLE()
                        rate = intLE()
                        input.skipBytes(6)
                        bits = shortLE()
                    }
                    0x64617461 -> { bytes = size; break }
                }
                input.seek(end + (size and 1))
            }
            require(rate > 0 && bits in listOf(16,24,32) && channels in 1..2 && bytes > 0)
            val stride = channels * (bits / 8)
            require(bytes % stride == 0)
            ReaderWave(rate, bits, channels, bytes.toLong()/stride)
        }
    }
}

internal suspend fun Context.readerProbe(style: ReaderStyle, language: String, progress: (String) -> Unit): String {
    check(LocalPolishVoice.ready(this)) { "Najpierw pobierz model i wybierz nagranie" }
    val session = LocalPolishVoice.Session()
    val graph = LocalPolishVoice.active(this)
    val raw = File.createTempFile("test-tts-", ".wav", cacheDir)
    val converted = File(raw.path + ".studio.wav")
    val reports = mutableListOf<String>()
    try {
        val sentence = when (language) {
            "en" -> "Hello! Can you hear my voice?"
            "ru" -> "Добрый день! Вы слышите мой голос?"
            else -> "Dzień dobry! Czy słyszysz mój głos?"
        }
        run {
            progress("Synteza Chatterbox • $language")
            val start = SystemClock.elapsedRealtime()
            val delivery = style.forPhrase(sentence)
            LocalPolishVoice.render(this, sentence, raw, session, language, graph, delivery)
            val elapsed = SystemClock.elapsedRealtime() - start
            val original = ReaderWave.read(raw)
            check(original.rate == 24000 && original.channels == 1)
            progress("Odtwarzanie głosu • 24 kHz")
            StudioPlayback().playFile(raw) {}
            progress("Sprawdzanie efektów głosu")
            shapeVoice(raw, delivery, sentence)
            progress("Sprawdzanie SoXR • 96 kHz")
            convertStudio(raw, converted)
            val result = ReaderWave.read(converted)
            check(result.rate == 96000 && result.bits == 24 && result.channels == 1) { "Niepoprawny format WAV" }
            val total = SystemClock.elapsedRealtime() - start
            reports.add(String.format(Locale.forLanguageTag("pl-PL"),
                "Synteza %.2f s • RTF %.2f • łącznie %.2f s • WAV %.2f s",
                elapsed / 1000.0, elapsed / 1000.0 / original.seconds, total / 1000.0, result.seconds))
        }
        return "Test zakończony • 96 kHz / 24 bity\n" + reports.joinToString("\n")
    } finally { raw.delete(); converted.delete(); session.close() }
}
