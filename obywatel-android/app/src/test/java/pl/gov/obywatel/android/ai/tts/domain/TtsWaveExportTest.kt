// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TtsWaveExportTest {
    @get:Rule val folder = TemporaryFolder()

    private val first = TtsPcmChunk(7, 16_000, 2, byteArrayOf(1, 2, 3, 4))
    private fun render(chunks: Flow<TtsPcmChunk>, budget: Int = 8): File = runBlocking {
        val engine = object : TtsEngine {
            override val engineId = "synthetic"
            override suspend fun load(voice: TtsVoiceDescriptor): TtsLoadResult = error("unused")
            override fun synthesize(text: String, options: TtsOptions) = chunks
            override suspend fun release() = Unit
        }
        engine.renderWavePreview("Próba", TtsOptions(), folder.root, budget)
    }

    @Test fun exactBudgetProducesAnInterleavedLittleEndianStereoWave() {
        val second = first.copy(sequence = 8, pcmS16Le = byteArrayOf(5, 6, 7, 8))
        val expected = "524946462c00000057415645666d74201000000001000200" +
            "803e000000fa00000400100064617461080000000102030405060708"
        assertArrayEquals(expected.chunked(2).map { it.toInt(16).toByte() }.toByteArray(),
            render(flowOf(first, second)).readBytes())
    }

    @Test fun invalidStreamsLeaveNoPartialPreviewAndPreserveExistingFiles() {
        val existing = folder.newFile("existing.wav").apply { writeText("fixture") }
        for (invalid in listOf(first.copy(sequence = 7), first.copy(sequence = 9),
            first.copy(sequence = 8, sampleRateHz = 8_000), first.copy(sequence = 8, channelCount = 1))) {
            assertThrows(IllegalArgumentException::class.java) { render(flowOf(first, invalid)) }
        }
        assertThrows(IllegalArgumentException::class.java) { render(flowOf(first), budget = 3) }
        assertThrows(IllegalArgumentException::class.java) { render(flowOf()) }
        assertThrows(CancellationException::class.java) {
            render(flow { emit(first); throw CancellationException("fixture") })
        }
        assertEquals(listOf(existing), folder.root.listFiles()!!.toList())
        assertEquals("fixture", existing.readText())
    }
}
