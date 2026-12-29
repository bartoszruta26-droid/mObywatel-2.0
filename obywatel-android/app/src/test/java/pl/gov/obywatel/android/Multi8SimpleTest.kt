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
    @Test fun excludesFailedPadProviders() {
        assertEquals(listOf("CPU","XNNPACK","NNAPI"),stockEngines(
            listOf("GPU","GPU_FIXED","QNN","NNAPI","CPU","XNNPACK","DSP")))
        assertEquals(listOf("CPU"),stockEngines(listOf("CPU","QNN")))
    }
}
