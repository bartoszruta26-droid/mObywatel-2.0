// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class VoiceTakesTest {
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
