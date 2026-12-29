// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class Multi8SimpleTest {
    @Test fun ignoresPersonalVoiceAndUnsupportedProvider() {
        val personal = ReaderStyle(slot=6,backend="GPU_FIXED",dialogue=3,cast=mapOf("A" to 3))
        val clean = personal.asStock(4)
        assertEquals(4,clean.stockSid)
        assertEquals(-1,clean.dialogue)
        assertTrue(clean.cast.isEmpty())
        assertEquals(0f,clean.dspStrength,0f)
        assertEquals(0f,clean.piperBlend,0f)
        assertEquals("LOCAL",clean.ssmlMode)
        assertEquals("PIPER_AUTO",clean.backend)
        assertEquals(4,clean.forPhrase("Dzień dobry!").stockSid)
        assertEquals(6,personal.slot)
    }
    @Test fun hybridChecksPrimaryProviderAndUsesExactLength() {
        val options = extendedMulti8Engines(listOf("CPU","XNNPACK","NNAPI","GPU","DSP","QNN"))
        assertTrue("NNAPI_FP16_FIXED_XNN" in options)
        assertEquals("NNAPI_FP16",multi8Device("NNAPI_FP16_FIXED_XNN"))
        assertEquals("GPU",multi8Device("GPU_FIXED_XNN"))
        assertEquals(123,multi8FixedLength("GPU_FIXED_XNN") { 123 })
        assertEquals(listOf("CPU"),extendedMulti8Engines(listOf("CPU")))
    }
    @Test fun rejectsUnpreparedDspAndClassifiesFailures() {
        val options = extendedMulti8Engines(listOf("CPU","DSP","QNN","DSP_FIXED","GPU","XNNPACK"))
        assertEquals(listOf("CPU","XNNPACK","GPU_FIXED","GPU_FIXED_XNN"),options)
        assertNotNull(multi8Incompatibility("Failed to finalize QNN graph"))
        assertNotNull(multi8Incompatibility("Brak operatorów DSP w profilu"))
        assertNull(multi8Incompatibility("Za mało wolnej pamięci"))
    }

    @Test fun stockSidSurvivesAndroidProsody() {
        for (sid in 0..7) {
            val cue = ReaderStyle(slot=6,dialogue=1).asStock(sid).forPhrase("Próba.").copy(pitch=2f)
            assertEquals(sid, cue.stockSid)
            assertEquals(0f, cue.dspStrength,0f)
        }
    }

    @Test fun staticDecoderSizesAreBounded() {
        assertEquals(2816L,multi8Samples(11L))
        assertEquals(34304L,multi8Samples(134L))
        assertTrue(runCatching { multi8Samples(0L) }.isFailure)
        assertTrue(runCatching { multi8Samples(Long.MAX_VALUE) }.isFailure)
        assertTrue("DEC_NNAPI" in extendedMulti8Engines(listOf("CPU","NNAPI")))
    }
    @Test fun excludesFailedPadProviders() {
        assertEquals(listOf("CPU","XNNPACK","NNAPI"),stockEngines(
            listOf("GPU","GPU_FIXED","QNN","NNAPI","CPU","XNNPACK","DSP")))
        assertEquals(listOf("CPU"),stockEngines(listOf("CPU","QNN")))
    }
}
