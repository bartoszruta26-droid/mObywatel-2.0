// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ReaderBookControlsTest {
    @Test fun polishRtf() {
        assertEquals("Łódź\nŻaba",readerRtf("""{\rtf1\ansi\ansicpg1250{\fonttbl Arial;}\u321?\'f3d\u378?\par \u379?aba}"""))
    }
    @Test fun rateAppliesToFlacAndWav() {
        for(rate in readerRates) {
            assertEquals(listOf(0L,1000L),flacOffsets(listOf(rate.toLong(),1L),rate))
            for(format in listOf(AudioExport.FLAC,AudioExport.WAV))
                assertTrue(readerEncoding(format,rate,24).contains("aresample=$rate:resampler=soxr:precision=24"))
            assertTrue(readerEncoding(AudioExport.MP3,rate,20).contains("48000"))
        }
    }
}
