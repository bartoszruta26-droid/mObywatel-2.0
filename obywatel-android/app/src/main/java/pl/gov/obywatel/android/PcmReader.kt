// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.media.*
import java.io.File
import java.io.RandomAccessFile
import kotlinx.coroutines.*

internal class PcmReader(private val seconds: Int): AutoCloseable {
    private var track: AudioTrack? = null
    val underruns: Int get() = track?.underrunCount ?: 0
    private var frames = 0L
    private val block = ByteArray(8192)

    private val markers = java.util.ArrayDeque<Pair<Long, suspend () -> Unit>>()
    fun hasMarkers() = markers.isNotEmpty()

    suspend fun notifyPlayed() {
        val t = track ?: return
        while (markers.isNotEmpty() && (t.playbackHeadPosition.toLong() and 0xffffffffL) >= markers.first.first) {
            val callback = markers.removeFirst().second
            withContext(Dispatchers.Main.immediate) { callback() }
        }
    }

    private fun open(rate: Int): AudioTrack {
        val minBytes = AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT)
        require(minBytes in 1..rate*20)
        val t = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(if (android.os.Build.VERSION.SDK_INT >= 31) maxOf(minBytes,rate*2*seconds.coerceIn(2,10)) else minBytes).build()
        track = t
        check(t.state == AudioTrack.STATE_INITIALIZED)
        if (android.os.Build.VERSION.SDK_INT >= 31) t.setStartThresholdInFrames(rate/20)
        t.play()
        return t
    }

    suspend fun drain() {
        val t = track ?: return
        if (frames == 0L) return
        withTimeout(15000L) {
            while ((t.playbackHeadPosition.toLong() and 0xffffffffL) < frames) {
                notifyPlayed()
                delay(10)
            }
            notifyPlayed()
        }
    }

    suspend fun play(file: File, fallback: StudioPlayback, ready: suspend () -> Unit) {
        val (info,offset) = ReaderWave.header(file)
        if (track != null && (track?.sampleRate != info.rate || info.bits != 16 || info.channels != 1)) {
            drain()
            close()
        }
        if (info.bits!=16 || info.channels!=1) return fallback.playFile(file,ready)
        val boundary = frames
        if (boundary==0L) ready()
        val t = track ?: try { open(info.rate) } catch (e: RuntimeException) {
            close()
            return fallback.playFile(file) {}
        }
        if (boundary > 0L) markers.addLast(boundary to ready)
        withContext(Dispatchers.IO) {
            RandomAccessFile(file,"r").use { input ->
                input.seek(offset)
                var left = info.frames*2
                while (left>0) {
                    val count = minOf(left,block.size.toLong()).toInt()
                    input.readFully(block,0,count)
                    var pos = 0
                    while (pos<count) {
                        ensureActive()
                        val n = t.write(block,pos,count-pos,AudioTrack.WRITE_NON_BLOCKING)
                        check(n>=0) { "Błąd strumienia PCM: $n" }
                        if (n==0) delay(8)
                        if (hasMarkers()) notifyPlayed()
                        pos+=n
                        frames+=n/2
                    }
                    left-=count
                }
            }
        }
        notifyPlayed()
    }

    override fun close() {
        val t = track ?: return
        markers.clear()
        track=null
        frames=0
        try {
            if (t.state==AudioTrack.STATE_INITIALIZED) { t.pause(); t.flush() }
        } finally { t.release() }
    }
}
