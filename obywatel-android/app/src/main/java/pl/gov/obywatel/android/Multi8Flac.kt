// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.*
import java.io.File

internal fun encodeReaderFiles(manifest: File, output: File, format: AudioExport, rate: Int = MULTI8_HQ_RATE, precision: Int = 20, soxr: Boolean = true) {
    val session = FFmpegKit.executeWithArguments(arrayOf("-nostdin", "-y", "-f", "concat",
        "-i", manifest.absolutePath, "-vn", *readerEncoding(format,rate,precision,soxr), output.absolutePath))
    check(ReturnCode.isSuccess(session.returnCode) && output.length() > 0) { "Błąd kodowania $format" }
}

internal fun flacBlocks(start: Int, end: Int, buffer: Int): List<IntRange> {
    require(start in 0..end)
    val size = buffer.coerceIn(3, 10)
    return (start until end step size).map { it until minOf(it+size, end) }
}

internal fun flacOffsets(frames: List<Long>, rate: Int = MULTI8_HQ_RATE): List<Long> {
    var sum = 0L
    return frames.map { n ->
        require(n > 0)
        val ms = sum * 1000L / rate
        sum += n
        ms
    }
}

private class FlacBlock(val indices: IntRange, val file: File, val offsets: List<Long>) {
    val player = MediaPlayer()
    val done = CompletableDeferred<Unit>()
    var linked = false

    suspend fun open() {
        val ready = CompletableDeferred<Unit>()
        player.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        player.setOnPreparedListener { ready.complete(Unit) }
        player.setOnCompletionListener { done.complete(Unit) }
        player.setOnErrorListener { _, _, _ ->
            val error = IllegalStateException("Android nie odtworzył FLAC. Wyłącz tryb FLAC w lektorze.")
            ready.completeExceptionally(error)
            done.completeExceptionally(error)
            true
        }
        player.setDataSource(file.path)
        player.prepareAsync()
        check(withTimeoutOrNull(15000L) { ready.await() } != null) { "Przekroczono czas otwierania FLAC" }
    }
    fun close() { player.release(); file.delete() }
}

// Keep only the playing block and its successor. Player ownership stays on Main.
internal suspend fun playMulti8Flac(dir: File, blocks: List<IntRange>,
    groups: String, rate: Int, precision: Int, render: suspend (Int) -> File, mark: suspend (Int) -> Unit
) = withContext(Dispatchers.Main.immediate) {
    val owned = mutableSetOf<FlacBlock>()
    suspend fun prepare(indices: IntRange): FlacBlock {
        val files = indices.map { i ->
            ensureActive()
            if (indices == blocks.first()) ReaderControl.quality.value =
                "Przygotowanie FLAC • ${i-indices.first+1}/${indices.count()}"
            render(i)
        }
        val output = File(dir, "block-${indices.first}.flac")
        val offsets = withContext(Dispatchers.IO) {
            val times = flacOffsets(files.map {
                val info = ReaderWave.read(it)
                check(info.rate == rate && info.bits == 24)
                info.frames.toLong()
            },rate)
            val manifest = File(dir,"block-${indices.first}.txt")
            manifest.writeText(files.joinToString("") { "file '${it.name}'\n" })
            encodeReaderFiles(manifest,output,AudioExport.FLAC,rate,precision)
            manifest.delete()
            files.forEach { it.delete() }
            times
        }
        return FlacBlock(indices,output,offsets).also { owned.add(it); it.open() }
    }

    try {
        supervisorScope {
            if (blocks.isEmpty()) return@supervisorScope
            var current = prepare(blocks.first())
            for (index in blocks.indices) {
                val playing = current
                ensureActive()
                mark(playing.indices.first)
                if (!playing.linked) playing.player.start()
                ReaderControl.quality.value = "FLAC • SoXR • $rate Hz / 24 bity • $groups"
                val next = blocks.getOrNull(index+1)?.let { range ->
                    async {
                        val upcoming = prepare(range)
                        if (!playing.done.isCompleted && playing.player.isPlaying) {
                            upcoming.linked = runCatching {
                                playing.player.setNextMediaPlayer(upcoming.player)
                            }.isSuccess
                        }
                        upcoming
                    }
                }
                var pos = 1
                while (!playing.done.isCompleted) {
                    val time = playing.player.currentPosition.toLong()
                    while (pos < playing.offsets.size && time >= playing.offsets[pos]) {
                        mark(playing.indices.first + pos)
                        pos++
                    }
                    delay(35)
                }
                playing.done.await()
                if (next != null) {
                    if (!next.isCompleted) ReaderControl.quality.value = "Przygotowanie kolejnego bloku FLAC…"
                    current = next.await()
                }
                owned.remove(playing)
                playing.close()
            }
        }
    } finally { owned.forEach { it.close() } }
}
