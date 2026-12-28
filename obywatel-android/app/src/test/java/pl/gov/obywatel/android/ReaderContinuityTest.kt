// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ReaderContinuityTest {
    private class Resource : AutoCloseable {
        var closed = 0
        override fun close() { closed++ }
    }

    @Test fun cacheReusesAndReleasesProfiles() = runBlocking {
        val cache = SpeakerCache<Resource>()
        val first = cache.acquire(0, 1) { Resource() }
        val second = cache.acquire(1, 1) { Resource() }
        assertSame(first, cache.acquire(0, 1) { error("Repeated encoding") })
        val third = cache.acquire(2, 1) { Resource() }
        assertEquals(1, second.closed)
        val changed = cache.acquire(0, 2) { Resource() }
        assertEquals(1, first.closed)
        cache.close()
        cache.close()
        assertEquals(1, third.closed)
        assertEquals(1, changed.closed)
        assertTrue(runCatching { cache.acquire(0, 1) { Resource() } }.isFailure)
    }

    private val cast = ReaderStyle(cast = linkedMapOf("jan" to 2, "anna" to 4))
    private fun read(text: String, multi: Boolean = true) =
        ReaderScene.plan(text, "pl", 110, cast, true, "", multi)

    @Test fun narratorReadsAttribution() {
        val parts = read("— Dzień dobry! — powiedziała Anna.")
        assertEquals(listOf(4,0), parts.map { cast.forPhrase(it).slot })
        assertEquals(listOf("Dzień dobry!", "powiedziała Anna."), parts.map(ReaderScript::plain))
    }

    @Test fun languageScopesRestoreTheNarrator() {
        val input = """<speak>Witaj!<lang xml:lang="en-US"><voice name="Jan">Good morning.</voice></lang><lang xml:lang="ru">Привет!</lang>Do widzenia.</speak>"""
        val parts = read(input)
        assertEquals(listOf("pl","en","ru","pl"), parts.map { ReaderScene.language(it,"pl") })
        assertEquals(listOf(0,2,0,0), parts.map { cast.forPhrase(it).slot })
        assertTrue(read(input, false).all { ReaderScene.language(it,"pl") == "pl" })
    }

    @Test fun inlineAliasDoesNotBreakSentence() {
        val line = read("""<speak>Jutro <sub alias="doktor">dr</sub> Jan przyjmie pacjenta.</speak>""")
        assertEquals("Jutro doktor Jan przyjmie pacjenta.", ReaderScript.plain(line.single()))
    }
}
