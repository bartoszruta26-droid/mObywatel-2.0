// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AiReaderTest {
    @Test fun splitKeepsTextAndUnicode() {
        val text = "a".repeat(449) + "😀" + " To jest zdanie. ".repeat(120)
        val parts = speechParts(text)
        assertEquals(text, parts.joinToString(""))
        assertTrue(parts.all { it.length <= 450 && !it.last().isHighSurrogate() })
        assertTrue(speechParts("").isEmpty())
    }

    @Test fun commandsAreExplicit() {
        assertEquals("resume", readerCommand(" WZNÓW! "))
        assertEquals("stop", readerCommand("zatrzymaj"))
        assertNull(readerCommand("nie czytaj"))
        assertNull(readerCommand(null))
    }

    @Test fun sentenceBreaksAvoidPolishAbbreviationsAndNumbers() {
        val sentence = "Słowo ".repeat(35) + "Koniec zdania."
        val text = sentence + " Spotkanie np. o godz. 12.30 na ul. Lipowej " + "dalej ".repeat(70)
        assertEquals(sentence, speechParts(text).first())
        assertEquals(text, speechParts(text).joinToString(""))
        val clause = "Słowo ".repeat(40) + ","
        assertEquals(clause, speechParts(clause + " dalej".repeat(50)).first())
    }

    @Test fun personalVoiceHasShortUnicodeSafeChunks() {
        val text = "ą".repeat(109) + "😀" + " Jeszcze jedno zdanie.".repeat(80)
        val chunks = speechParts(text, 110)
        assertEquals(text, chunks.joinToString(""))
        assertTrue(chunks.all { it.length <= 110 && !it.last().isHighSurrogate() })
    }

    @Test fun studioUsesSoxrHqAt92kAndVhqAt48k() {
        for (format in AudioExport.entries) {
            val args = readerEncoding(format).toList()
            val rate = if (format in listOf(AudioExport.WAV, AudioExport.FLAC)) "92000" else "48000"
            assertEquals(rate, args[args.indexOf("-ar") + 1])
            assertEquals("aresample=$rate:resampler=soxr:precision=${if (rate == "92000") 20 else 28}", args[args.indexOf("-af") + 1])
        }
        assertTrue("320k" in readerEncoding(AudioExport.MP3))
        assertTrue("pcm_s24le" in readerEncoding(AudioExport.WAV))
        assertTrue("24" in readerEncoding(AudioExport.FLAC))
    }
}
