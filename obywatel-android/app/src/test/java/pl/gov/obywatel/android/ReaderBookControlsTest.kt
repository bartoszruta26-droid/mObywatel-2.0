// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ReaderBookControlsTest {
    @Test fun wordPieceTable() {
        val buf=java.nio.ByteBuffer.allocate(19*512).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        buf.putLong(0,0xe11ab1a1e011cfd0UL.toLong())
        buf.putShort(30,9.toShort())
        buf.putInt(48,1).putInt(68,-2).putInt(76,0)
        for(i in 0..17) buf.putInt(512+4*i,if(i in listOf(0,1,9,17)) -2 else i+1)
        fun stream(off:Int,name:String,id:Int) {
            buf.position(off)
            buf.put(name.toByteArray(Charsets.UTF_16LE))
            buf.putShort(off+64,(name.length*2+2).toShort())
            buf.putInt(off+116,id).putInt(off+120,4096)
        }
        stream(1152,"WordDocument",2)
        stream(1280,"0Table",10)
        val text="Żółty dom"
        buf.putInt(1536+76,text.length)
        buf.position(1536+1024)
        buf.put(text.toByteArray(Charsets.UTF_16LE))
        buf.put(5632,2.toByte()).putInt(5633,16).putInt(5641,text.length).putInt(5647,1024)
        assertEquals(text,readerDoc(buf.array()))
    }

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
