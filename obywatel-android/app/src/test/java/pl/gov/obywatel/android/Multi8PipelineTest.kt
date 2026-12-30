// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class Multi8PipelineTest {
    @Test fun overlapWithoutReordering() = runBlocking {
        withTimeout(5000) {
            val nextStarted=CompletableDeferred<Unit>()
            val queue=Multi8Lookahead.staged(this,false) { i, release ->
                release()
                if(i==0) nextStarted.await() else nextStarted.complete(Unit)
                i
            }
            queue.fill(0,2,2)
            assertEquals(0,queue.take(0).await())
            assertEquals(1,queue.take(1).await())
        }
    }

    @Test fun disabledMarkupKeepsWords() = runBlocking {
        val text="""<speak>Ala<break time="9s"/><prosody rate="50%">czyta.</prosody></speak>"""
        assertEquals("Ala czyta.",ReaderSsml.prepare(null,text,"OFF"))
        assertEquals("OFF", ReaderStyle(ssmlMode="OFF").asStock(2).ssmlMode)
        assertEquals("2 < 3",ReaderSsml.plainText("2 < 3"))
        assertEquals(350,readerGap(ReaderStyle(stockSid=0),"\uE000"+(0xE100+5000).toChar()+"\uE001"))
    }
    @Test fun noSoxrOnExport() {
        for(format in AudioExport.entries)
            assertFalse(readerEncoding(format,22050,20,false).any { it.contains("soxr") })
    }
}
