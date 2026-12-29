// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.*

class ReaderProbeTest {
    @Test fun automaticPrecisionPrefersInstalledQ4AndRespectsManualSelection() {
        assertEquals("language_model_q4", readerPrecision(null, true, true))
        assertEquals("language_model_q4", readerPrecision(null, false, false))
        assertEquals("language_model", readerPrecision(null, false, true))
        assertEquals("language_model", readerPrecision("language_model", true, true))
        assertEquals("language_model_q4", readerPrecision("language_model_q4", false, true))
        assertEquals("AUTO", ReaderStyle().backend)
        assertEquals(4, ReaderStyle().threads)
    }

    @Test fun audioAcceleratorsAreNeverReportedAsTokenGenerators() {
        for (mode in listOf("PAD", "NNAPI", "QNN", "CPU")) {
            assertEquals("CPU", readerGenerationBackend(mode, false, true))
        }
        for (mode in listOf("AUTO", "XNNPACK")) {
            assertEquals("XNNPACK", readerGenerationBackend(mode, false, true))
            assertEquals("CPU", readerGenerationBackend(mode, true, true))
            assertEquals("CPU", readerGenerationBackend(mode, false, false))
        }
    }

    @Test fun probeTimeoutRequestsNativeStopAndWaitsForCleanup() = runBlocking {
        val stopped = java.util.concurrent.CountDownLatch(1)
        val complete = runReaderProbe(150, { stopped.countDown() }) {
            withContext(Dispatchers.Default) {
                check(stopped.await(5, java.util.concurrent.TimeUnit.SECONDS))
            }
        }
        assertFalse(complete)
        assertEquals(0L, stopped.count)
        assertTrue(runReaderProbe(5000, {}) {})
    }

    @Test fun previewWritesMonoSourceWithoutNativeCode() {
        val file = File.createTempFile("voice", ".wav")
        try {
            val pcm = FloatArray(72000) { if (it % 2 == 0) 0.3f else -0.3f }
            writeVoiceWave(pcm, file)
            assertEquals(ReaderWave(24000, 16, 1, 72000L), ReaderWave.read(file))
            assertTrue(ReaderWave.reference(file).hasReaderSignal())
        } finally { file.delete() }
    }

    @Test fun importsPcmWithStereoAndDifferentRatesWithoutNativeLibraries() {
        val tmp = File.createTempFile("voice", ".wav")
        try {
            for ((rate, bits) in listOf(44100 to 16, 48000 to 24, 24000 to 32)) {
                val stride = 2 * bits / 8
                val size = rate * 3 * stride
                val b = ByteBuffer.allocate(44 + size).order(ByteOrder.LITTLE_ENDIAN)
                b.put("RIFF".toByteArray()).putInt(size + 36).put("WAVEfmt ".toByteArray())
                    .putInt(16).putShort(1).putShort(2).putInt(rate).putInt(rate * stride)
                    .putShort(stride.toShort()).putShort(bits.toShort()).put("data".toByteArray()).putInt(size)
                repeat(rate * 3) { frame ->
                    repeat(2) {
                        repeat(bits / 8 - 1) { b.put(0.toByte()) }
                        b.put((if (frame % 100 < 50) -32 else 32).toByte())
                    }
                }
                tmp.writeBytes(b.array())
                val pcm = ReaderWave.reference(tmp)
                assertEquals(72000, pcm.size)
                assertTrue(pcm.hasReaderSignal())
                assertEquals(-0.25f, pcm[10], 0.01f)
                tmp.writeBytes(b.array().copyOf(100))
                assertTrue(runCatching { ReaderWave.reference(tmp) }.isFailure)
            }
        } finally { tmp.delete() }
    }

    @Test fun rejectsSilenceClicksOffsetAndInvalidSamples() {
        val samples = FloatArray(72000)
        assertFalse(samples.hasReaderSignal())
        samples[50] = 1f
        assertFalse(samples.hasReaderSignal())
        samples.fill(0.1f)
        assertFalse(samples.hasReaderSignal())
        for (i in 1000..5000) samples[i] = if (i % 80 < 40) 0.02f else -0.02f
        assertTrue(samples.hasReaderSignal())
        samples[samples.lastIndex] = Float.NaN
        assertFalse(samples.hasReaderSignal())
    }

    @Test fun anchorSurvivesInsertedSentencesAndRepeatedLines() {
        val lines = listOf("Powtórka.", "Wstęp.", "Dalej.", "Powtórka.")
        assertEquals(3, ReaderProgress.locate(lines, 2, ReaderProgress.anchor("Powtórka.")))
        assertEquals(1, ReaderProgress.locate(lines, 0, ReaderProgress.anchor("Wstęp.")))
        assertEquals(3, ReaderProgress.locate(lines, 99, null))
        assertEquals(0, ReaderProgress.locate(emptyList(), 3, null))
    }

    @Test fun readsPaddedMetadataAndRejectsTruncation() {
        val tmp = File.createTempFile("reader", ".wav")
        try {
            val b = ByteBuffer.allocate(60).order(ByteOrder.LITTLE_ENDIAN)
            b.put("RIFF".toByteArray()).putInt(52).put("WAVEfmt ".toByteArray())
                .putInt(16).putShort(1).putShort(1).putInt(96000).putInt(288000)
                .putShort(3).putShort(24).put("JUNK".toByteArray()).putInt(1).putShort(0)
                .put("data".toByteArray()).putInt(6).put(ByteArray(6))
            tmp.writeBytes(b.array())
            assertEquals(ReaderWave(96000, 24, 1, 2L), ReaderWave.read(tmp))
            tmp.writeBytes(b.array().copyOf(59))
            assertTrue(runCatching { ReaderWave.read(tmp) }.isFailure)
        } finally { tmp.delete() }
    }
}
