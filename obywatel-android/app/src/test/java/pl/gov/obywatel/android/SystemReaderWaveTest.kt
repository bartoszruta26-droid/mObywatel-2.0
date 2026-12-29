// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class SystemReaderWaveTest {
    @Test fun skipMetadataAndIgnoreTrailingChunks() {
        val file = File.createTempFile("system-reader", ".wav")
        try {
            val raw = java.nio.ByteBuffer.allocate(68).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            raw.put("RIFF".toByteArray()).putInt(60).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(1).putInt(24000).putInt(48000).putShort(2).putShort(16)
                .put("JUNK".toByteArray()).putInt(3).putInt(0)
                .put("data".toByteArray()).putInt(4).putInt(42)
                .put("JUNK".toByteArray()).putInt(0)
            file.writeBytes(raw.array())
            val (format, start) = ReaderWave.header(file)
            assertEquals(56L, start)
            assertEquals(2L, format.frames)
            assertEquals(24000, format.rate)
            file.writeBytes(raw.array().copyOf(59))
            assertTrue(runCatching { ReaderWave.header(file) }.isFailure)
        } finally { file.delete() }
    }

    @Test fun longPolishSentenceIsNotTruncated() {
        val text = "To jest dłuższe zdanie do przeczytania, ".repeat(9) + "a to jego koniec."
        val chunks = speechParts(text, 64)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length in 1..64 })
        assertEquals(text, chunks.joinToString(""))
    }
}
