// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ReaderSceneTest {
    private val cast = ReaderStyle(slot = 0, cast = linkedMapOf("anna" to 2, "jan" to 4))
    private fun read(text: String, style: ReaderStyle = cast) = ReaderScene.plan(text, "pl", 110, style, true, "")

    @Test fun speakersStayAssignedAcrossSentences() {
        val parts = read("Anna: Dziękuję. Do jutra!\nJan: Dobrze.\n— Tak.\n— Nie.\nNarracja.")
        assertEquals(listOf(2,2,4,2,4,0), parts.map { cast.forPhrase(it).slot })
        assertEquals("Dziękuję.", ReaderScript.plain(parts.first()))
        assertEquals("Tak.", ReaderScript.plain(parts[3]))
    }

    @Test fun unapprovedProfileIsNeverSelected() {
        val part = read("""<speak><voice name="Jan">Dobrze.</voice></speak>""", ReaderStyle()).single()
        assertEquals(0, ReaderStyle().forPhrase(part).slot)
        assertEquals("Dobrze.", ReaderScript.plain(part))
    }

    @Test fun scopedControlsRestoreDefaults() {
        val parts = read("""<speak><voice name="Anna"><prosody rate="80%" pitch="+2st" volume="-3dB">Ciszej.</prosody></voice><break time="300ms"/>Koniec.</speak>""")
        val first = cast.forPhrase(parts.first())
        assertEquals(2, first.slot)
        assertEquals(.8f, first.rate, .001f)
        assertEquals(2f, first.pitch, .001f)
        assertEquals(-3, first.gain)
        assertEquals(300, ReaderScript.pauseMs(parts.first()))
        assertEquals(0, cast.forPhrase(parts.last()).slot)
        assertEquals(1f, cast.forPhrase(parts.last()).rate, .001f)
        assertEquals("Ciszej.", ReaderScript.plain(parts.first()))
    }

    @Test fun polishContextAndMeasurements() {
        assertEquals("od dwóch do pięciu kilogramów", ReaderScript.polish("od 2 do 5 kg", false))
        assertEquals("po dwudziestu dwóch minutach", ReaderScript.polish("po 22 min", false))
        assertEquals("z trzema mililitrami", ReaderScript.polish("z 3 ml", false))
        assertEquals("sto dwadzieścia na osiemdziesiąt milimetrów słupa rtęci", ReaderScript.polish("120/80 mmHg", true))
        assertEquals("nerw promieniowy", ReaderScript.polish("nervus radialis", true))
    }

    @Test fun calendarAndTelephone() {
        val date = read("""<speak><say-as interpret-as="date" format="ymd">20260321</say-as></speak>""")
        assertEquals("dwudziestego pierwszego marca dwa tysiące dwudziestego szóstego roku", ReaderScript.plain(date.single()))
        assertEquals("plus cztery osiem zero dwa", ReaderScript.plain(read("""<speak><say-as interpret-as="telephone">+48 02</say-as></speak>""").single()))
        assertEquals("od jednej do dwóch minut", ReaderScript.polish("od 1 do 2 min", false))
    }

    @Test fun emotionIsBoundedAndOptional() {
        assertTrue(cast.forPhrase("Cieszę się.").emotion > cast.emotion)
        assertTrue(cast.forPhrase("Nie cieszę się.").emotion < cast.emotion)
        assertEquals(.5f, cast.copy(intonation = false).forPhrase("Brawo!").emotion, .001f)
    }
}
