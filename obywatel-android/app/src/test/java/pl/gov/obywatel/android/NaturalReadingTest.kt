// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import pl.gov.obywatel.android.ai.tts.domain.TtsReadingPlanner

class NaturalReadingTest {
    @Test fun keepsClausesTogetherAndRespectsParagraphs() {
        val n = TtsReadingPlanner.plan("Wieje wiatr, szumią drzewa.\n\nCzy słyszysz ciszę?").normalization
        val phrases = readingPhrases(n.text,n.prosodyPlan,1f,1f,420)
        assertEquals(2,phrases.size)
        assertTrue(phrases.first().text.contains("wiatr, szumią"))
        assertTrue(phrases.first().gapMs > 0)
        assertTrue(phrases.last().text.endsWith("?"))
    }

    @Test fun boundedSpeechPreservesNormalizedNumbersAndPolishLetters() {
        val n = TtsReadingPlanner.plan("Łódź, godzina 12:45. Odległość wynosi 3,5 km.").normalization
        val phrases = readingPhrases(n.text,n.prosodyPlan,1f,1f,12)
        fun compact(s: String) = s.filterNot { it.isWhitespace() }
        assertEquals(compact(n.text), compact(phrases.joinToString("") { it.text }))
        assertTrue(phrases.all { it.text.length <= 12 })
    }
}
