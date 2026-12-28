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
}
