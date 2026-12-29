// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class VoiceTakesTest {
    @Test fun twentyFullTakesCoverEveryFrameWithoutOverlongEncoderInputs() {
        val clip = FloatArray(480000) { if (it % 32 < 16) 0.1f else -0.2f }
        val packed = VoiceTakes.pack(List(20) { clip })
        assertEquals(VoiceTakes.MAX_BYTES, packed.size)
        val restored = VoiceTakes.unpack(packed)
        assertEquals(20, restored.size)
        var frames = 0
        for (take in restored) {
            val windows = VoiceTakes.windows(take)
            assertEquals(2, windows.size)
            windows.forEach { assertEquals(240000, it.size); frames += it.size }
        }
        assertEquals(9600000, frames)
        assertTrue(runCatching { VoiceTakes.pack(List(21) { clip }) }.isFailure)
        assertTrue(runCatching { VoiceTakes.pack(listOf(clip.copyOf(480001))) }.isFailure)
        val uneven = VoiceTakes.windows(clip.copyOf(240001))
        assertEquals(listOf(120000,120001), uneven.map { it.size })
        val mean = VoiceTakes.average(List(20) { i -> FloatArray(20) { if (it == i) 1f else 0f } })
        assertTrue(mean.all { it > 0f })
        java.nio.ByteBuffer.wrap(packed).order(java.nio.ByteOrder.LITTLE_ENDIAN).putInt(4,21)
        assertTrue(runCatching { VoiceTakes.unpack(packed) }.isFailure)
    }

    @Test fun allThirtySecondsSurvivePackingAndBackup() {
        val clips = List(3) { take -> FloatArray(240000) { if (it % 32 < 16) 0.1f * (take+1) else -0.2f } }
        val packed = VoiceTakes.pack(clips)
        val restored = VoiceTakes.unpack(packed)
        assertEquals(720000, restored.sumOf { it.size })
        clips.indices.forEach { assertArrayEquals(clips[it], restored[it], 0f) }
        assertTrue(runCatching { VoiceTakes.unpack(packed.copyOf(packed.size-4)) }.isFailure)
        val single = VoiceTakes.pack(clips.take(1))
        assertEquals(960000, single.size)
        assertArrayEquals(clips.first(), VoiceTakes.unpack(single).single(), 0f)
    }

    @Test fun everyTakeContributesToSpeakerVector() {
        val vector = VoiceTakes.average(listOf(floatArrayOf(1f,0f,0f),floatArrayOf(0f,1f,0f),floatArrayOf(0f,0f,1f)))
        assertArrayEquals(floatArrayOf(0.57735f,0.57735f,0.57735f), vector, 0.0001f)
    }

    @Test fun optionalGraphsAreRecognized() {
        assertEquals("language_model_fp16", readerPrecision(null, false, true, true, false))
        assertEquals("language_model_q4f16", readerPrecision(null, false, true, true, true))
        assertEquals("language_model_q4", readerPrecision(null, true, true, true, true))
        assertEquals("language_model_fp16", readerPrecision("language_model_fp16", true, true, true, true))
        assertNotNull(Class.forName("com.arthenica.smartexception.java.Exceptions", false, javaClass.classLoader))
    }
}
