// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ReaderSsmlTest {
    @Test fun neverAcceptGeneratedWordsOrTags() {
        val text = "AT&T <test> 12,5 mg\n— Dobry dzień!"
        val xml = ReaderSsml.markup(text,"<voice>zmiana</voice>")
        assertEquals(ReaderSsml.markup(text),xml)
        assertTrue(xml.contains("AT&amp;T &lt;test&gt;"))
        assertEquals(xml,ReaderSsml.markup(xml))
        val parts = ReaderScene.plan(xml,"pl",160,ReaderStyle(),false,"")
        assertEquals("AT&T <test> 12,5 mg",ReaderScript.plain(parts.first()))
        assertEquals(60,ReaderScript.pauseMs(parts.first()))
    }

    @Test fun onlyTimingCanChange() {
        val xml = ReaderSsml.markup("Próba głosu.","SLOW")
        assertTrue(xml.contains("96%"))
        val part = ReaderScene.plan(xml,"pl",160,ReaderStyle(),false,"").single()
        assertEquals(.96f,ReaderStyle().forPhrase(part).rate,.001f)
        assertEquals("Próba głosu.",ReaderScript.plain(part))
    }

    @Test fun sentenceProsodyAddsToUserControls() {
        val style = ReaderStyle(pitch=1f,gain=-4,rate=.9f)
        val xml = ReaderSsml.markup("Czy to działa? Tak! Cena wynosi 12345 zł.")
        val parts = ReaderScene.plan(xml,"pl",160,style,false,"")
        assertEquals(3,parts.size)
        assertEquals(2.2f,style.forPhrase(parts[0]).pitch,.01f)
        assertEquals(0,readerGap(style,parts[0]))
        assertEquals(60,readerGap(style.copy(sentenceGap=60),parts[0]))
        assertEquals(-2,style.forPhrase(parts[1]).gain)
        assertTrue(style.forPhrase(parts[2]).rate < .9f)
    }

    @Test fun manualParagraphAndPercentPitch() {
        val style = ReaderStyle()
        val part = ReaderScene.plan("""<speak><p><prosody pitch="+10%">Pytanie?</prosody></p></speak>""","pl",160,style,false,"").single()
        assertTrue(style.forPhrase(part).pitch>1f)
        assertEquals(350,ReaderScript.pauseMs(part))
    }

    @Test fun noStackedPausesOrForcedSentenceBoundaries() {
        val style = ReaderStyle(readMode="THREE",sentenceGap=40,breath=80,pause=60)
        val xml = ReaderSsml.markup("Pierwsze. Drugie. Trzecie.")
        val parts = ReaderScene.plan(xml,"pl",160,style,false,"")
        assertEquals(1,parts.size)
        assertEquals(80,readerGap(style,parts.first()))
        assertEquals(0,readerGap(ReaderStyle(sentenceGap=0),"Koniec."))
        val pcm = FloatArray(1200) { if (it in 250..349 || it in 850..949) .2f else 0f }
        val trimmed = trimPiperSilence(pcm,1000,100)
        assertEquals(324,trimmed.size)
        assertEquals(200,trimmed.count { it==.2f })
    }
}
