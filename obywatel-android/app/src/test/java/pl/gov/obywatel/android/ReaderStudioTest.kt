// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ReaderStudioTest {
    @Test fun syntaxAndPauses() {
        val text = ReaderScript.decode("""<speak>Witaj.<break time="450ms"/><sub alias="doktor">dr</sub> Jan.</speak>""")
        val parts = ReaderScript.chunks(ReaderScript.polish(text, true), 110)
        assertEquals(450, ReaderScript.pauseMs(parts.first()))
        assertEquals("Witaj.", ReaderScript.plain(parts.first()))
        assertEquals("doktor Jan.", ReaderScript.plain(parts.last()))
    }

    @Test fun emphasisIsNotSpokenAsMarkup() {
        val parts = ReaderScript.chunks(ReaderScript.decode("<speak>Ala <emphasis>ma</emphasis> kota.</speak>"), 110)
        assertEquals(listOf("Ala", "ma", "kota."), parts.map(ReaderScript::plain))
    }

    @Test fun medicalAndInflection() {
        assertEquals("przez dwie minuty i po pięciu dniach", ReaderScript.polish("przez 2 min i po 5 dni", true))
        assertEquals("em er i", ReaderScript.polish("MRI", true))
        assertEquals("MRI", ReaderScript.polish("MRI", false))
    }

    @Test fun dialogueAndSentences() {
        val parts = ReaderScript.chunks("Wrócił. Usiadł.\n— Dzień dobry! Jak się masz?", 110)
        assertEquals(4, parts.size)
        assertTrue(parts.takeLast(2).all { it.startsWith("—") })
        assertEquals("Jak się masz?", ReaderScript.plain(parts.last()))
    }

    @Test fun durationCasesAndCapitalization() {
        assertEquals("Przez dwadzieścia dwie minuty", ReaderScript.polish("Przez 22 min", false))
        assertEquals("przez dwanaście sekund", ReaderScript.polish("przez 12 s", false))
        assertEquals("po czterdziestu pięciu dniach", ReaderScript.polish("po 45 dni", false))
        assertEquals("przed sześcioma godzinami", ReaderScript.polish("przed 6 godz", false))
        assertEquals("do dziewięćdziesięciu dziewięciu minut", ReaderScript.polish("do 99 min", false))
    }

    @Test fun termsRespectModeAndBoundaries() {
        assertEquals("SpO₂ vena", ReaderScript.polish("SpO₂ vena", false))
        assertEquals("es pe o dwa wena XLDL", ReaderScript.polish("SpO₂ vena XLDL", true))
    }

    @Test fun phraseAccentHasLimitsAndCanBeDisabled() {
        val style = ReaderStyle()
        assertTrue(style.forPhrase("Tak?").emotion > style.emotion)
        assertEquals(.5f, style.copy(intonation = false).forPhrase("Tak!").emotion, .001f)
        assertEquals(1f, style.copy(emotion = .9f).forPhrase("\uE002Tak!").emotion, .001f)
    }

    @Test fun threeClipsShareTenSecondsAndFadeAtJoins() {
        val result = joinReferences(listOf(.04f, .08f, .12f).map { level -> FloatArray(96000) { level } })
        assertEquals(240000, result.size)
        for (start in listOf(0, 80000, 160000)) {
            assertEquals(0f, result[start], .001f)
            assertEquals(.08f, result[start + 1000], .001f)
            assertEquals(0f, result[start + 79999], .001f)
        }
    }

    @Test fun invalidClipRejectsWholeProfile() {
        val good = FloatArray(72000) { .1f }
        for (bad in listOf(FloatArray(72000), FloatArray(71999), FloatArray(72000) { Float.NaN })) {
            assertTrue(runCatching { joinReferences(listOf(good, bad)) }.isFailure)
        }
    }
}
