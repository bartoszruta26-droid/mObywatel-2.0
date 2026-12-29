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
        assertEquals(120,ReaderScript.pauseMs(parts.first()))
    }

    @Test fun onlyTimingCanChange() {
        val xml = ReaderSsml.markup("Próba głosu.","SLOW")
        assertTrue(xml.contains("96%"))
        val part = ReaderScene.plan(xml,"pl",160,ReaderStyle(),false,"").single()
        assertEquals(.96f,ReaderStyle().forPhrase(part).rate,.001f)
        assertEquals("Próba głosu.",ReaderScript.plain(part))
    }
}
