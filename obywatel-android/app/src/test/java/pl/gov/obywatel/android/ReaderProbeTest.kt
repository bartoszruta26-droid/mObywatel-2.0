// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class ReaderProbeTest {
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
