// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.os.SystemClock
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
        fun read(file: File): ReaderWave = header(file).first

        internal fun header(file: File): Pair<ReaderWave, Long> = RandomAccessFile(file, "r").use { input ->
            fun shortLE() = java.lang.Short.reverseBytes(input.readShort()).toInt() and 65535
            fun intLE() = Integer.reverseBytes(input.readInt())
            require(input.readInt() == 0x52494646)
            input.skipBytes(4)
            require(input.readInt() == 0x57415645)
            var rate = 0
            var bits = 0
            var channels = 0
            var bytes = 0
            var offset = 0L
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
                        if (type == 65534) {
                            require(size >= 40)
                            input.skipBytes(8)
                            require(intLE() == 1) { "Wymagany WAV PCM" }
                        }
                    }
                    0x64617461 -> { bytes = size; offset = input.filePointer; break }
                }
                input.seek(end + (size and 1))
            }
            require(rate > 0 && bits in listOf(16,24,32) && channels in 1..2 && bytes > 0)
            val stride = channels * (bits / 8)
            require(bytes % stride == 0)
            ReaderWave(rate, bits, channels, bytes.toLong()/stride) to offset
        }

        // Bounded PCM path for devices without the native FFmpeg libraries.
        fun reference(file: File): FloatArray = reference(file, false)

        fun reference(file: File, piper: Boolean): FloatArray {
            val (wav, offset) = header(file)
            require(wav.rate in 8000..192000)
            if (piper) require(wav.frames in 1L..wav.rate * 60L && file.length() <= 32000000L) {
                "Zbyt długi lub pusty fragment Piper. Podziel tekst na zdania."
            }
            val frames = if (piper) wav.frames.toInt() else minOf(wav.frames, wav.rate * 20L).toInt()
            require(piper || frames >= wav.rate * 3) { "WAV ma mniej niż 3 sekundy" }
            val raw = ByteArray(frames * wav.channels * (wav.bits / 8))
            RandomAccessFile(file, "r").use { it.seek(offset); it.readFully(raw) }
            val data = java.nio.ByteBuffer.wrap(raw).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            fun next(): Float = when (wav.bits) {
                16 -> data.short / 32768f
                24 -> ((data.get().toInt() and 255) or (data.short.toInt() shl 8)) / 8388608f
                else -> data.int / 2147483648f
            }
            val mono = FloatArray(frames) { if (wav.channels == 1) next() else (next() + next()) * 0.5f }
            if (wav.rate == 24000) return mono
            val cutoff = minOf(1.0, 24000.0 / wav.rate)
            val kernels = Array(256) { phase ->
                val weights = DoubleArray(64) { tap ->
                    val x = tap - 31 - phase / 256.0
                    val a = Math.PI * x
                    val sinc = if (x == 0.0) cutoff else Math.sin(a * cutoff) / a
                    sinc * (0.5 + 0.5 * Math.cos(a / 32))
                }
                val sum = weights.sum()
                FloatArray(64) { (weights[it] / sum).toFloat() }
            }
            return FloatArray((frames * 24000L / wav.rate).toInt()) { i ->
                val pos = i * wav.rate.toLong()
                val base = (pos / 24000).toInt() - 31
                val weights = kernels[(pos % 24000 * 256 / 24000).toInt()]
                var value = 0f
                for (j in weights.indices) if (base + j in mono.indices) value += mono[base + j] * weights[j]
                value.coerceIn(-1f, 1f)
            }
        }
    }
}

internal fun readerRamMinimum(graph: String) = when (graph) {
    "language_model" -> 3500000000L
    "language_model_fp16" -> 2200000000L
    else -> 1100000000L
}

internal const val PROBE_STEPS = 48

internal fun writeVoiceWave(wave: FloatArray, output: File) = writeVoiceWave(wave, output, 24000)

internal fun writeVoiceWave(wave: FloatArray, output: File, rate: Int) {
    require(rate in 8000..192000)
    val bytes = ByteBuffer.allocate(44 + wave.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    bytes.put("RIFF".toByteArray()).putInt(bytes.capacity()-8).put("WAVEfmt ".toByteArray())
        .putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        .put("data".toByteArray()).putInt(wave.size * 2)
    wave.forEach { bytes.putShort((it.coerceIn(-1f, 1f) * 32767).toInt().toShort()) }
    output.writeBytes(bytes.array())
}

// Keep the termination handle alive until both the worker and the cancellation
// observer have finished. ORT cannot interrupt native session construction.
internal suspend fun runReaderProbe(limitMs: Long, stop: () -> Unit, work: suspend () -> Unit): Boolean =
    withTimeoutOrNull(limitMs) {
        coroutineScope {
            val owner = currentCoroutineContext().job
            val observer = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) {
                try { awaitCancellation() } finally { if (owner.isCancelled) runCatching { stop() } }
            }
            try {
                work()
                true
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                throw e
            } finally { observer.cancel() }
        }
    } ?: false

internal suspend fun Context.readerProbe(style: ReaderStyle, language: String, progress: (String) -> Unit): String {
    check(LocalPolishVoice.ready(this)) { "Najpierw pobierz model i wybierz nagranie" }
    val graph = LocalPolishVoice.active(this)
    val raw = File.createTempFile("test-tts-", ".wav", cacheDir)
    val reports = mutableListOf<String>()
    try {
        val sentence = when (language) {
            "en" -> "Hello!"
            "ru" -> "Привет!"
            else -> "Cześć!"
        }
        run {
            progress("Synteza Chatterbox • $language • ${style.backend}")
            val start = SystemClock.elapsedRealtime()
            val delivery = style.forPhrase(sentence)
            val app = this
            var stage = "Start"
            coroutineScope {
                var lastProgress = SystemClock.elapsedRealtime()
                val monitor = launch {
                    while (isActive) {
                        delay(1000)
                        check(SystemClock.elapsedRealtime() - lastProgress < 360000L) {
                            "Brak postępu przez 6 min • $stage • sprawdź wariant Q4 i wolną pamięć"
                        }
                    }
                }
                try {
                    LocalPolishVoice.exclusiveProbe {
                        app.externalVoiceProbe(raw, sentence, language, graph, delivery.copy(backend = style.backend)) {
                            if (it != stage) lastProgress = SystemClock.elapsedRealtime()
                            stage = it
                            progress(it)
                        }
                    }
                } finally { monitor.cancel() }
            }
            val elapsed = SystemClock.elapsedRealtime() - start
            val original = ReaderWave.read(raw)
            check(original.rate == 24000 && original.channels == 1)
            progress("Odtwarzanie głosu • 24 kHz")
            var startDelayMs = 0L
            StudioPlayback { startDelayMs = SystemClock.elapsedRealtime() - start }.playFile(raw) {}
            reports.add("Do startu odtwarzacza • $startDelayMs ms (bez opóźnienia głośnika lub Bluetooth)")
            val total = SystemClock.elapsedRealtime() - start
            reports.add(String.format(Locale.forLanguageTag("pl-PL"),
                "Synteza %.2f s • RTF %.2f • łącznie %.2f s • WAV %.2f s",
                elapsed / 1000.0, elapsed / 1000.0 / original.seconds, total / 1000.0, original.seconds))
        }
        return "Odtworzono klon głosu • 24 kHz • ustawienie ${style.backend}\n" + reports.joinToString("\n")
    } finally { raw.delete() }
}

internal suspend fun Context.readerStudioProbe(): String = withContext(Dispatchers.IO) {
    val raw = File.createTempFile("test-resample-", ".wav", cacheDir)
    val converted = File(raw.path + ".studio.wav")
    try {
        // A short impulse exercises the converter without reading any saved voice.
        writeVoiceWave(FloatArray(12000).also { it[6000] = 0.5f }, raw)
        convertStudio(raw, converted)
        val result = ReaderWave.read(converted)
        check(result.rate == 92000 && result.bits == 24 && result.channels == 1 &&
            result.frames == 46000L) { "Błędny format lub czas trwania WAV" }
        "SoXR działa • 92 kHz / 24 bity"
    } finally { raw.delete(); converted.delete() }
}
