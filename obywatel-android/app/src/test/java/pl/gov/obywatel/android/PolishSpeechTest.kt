// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PolishSpeechTest {
    @Test fun inflection() {
        assertEquals("jeden kilogram, dwa kilogramy, dwanaście kilogramów, dwadzieścia dwa kilogramy",
            PolishSpeech.prepare("1 kg, 2 kg, 12 kg, 22 kg"))
        assertEquals("dwie minuty i dwadzieścia dwie sekundy", PolishSpeech.prepare("2 min i 22 s"))
        assertEquals("minus trzy przecinek pięć stopnia Celsjusza", PolishSpeech.prepare("-3,5°C"))
        assertEquals("dwa złote i pięć groszy", PolishSpeech.prepare("2,05 zł"))
    }
    @Test fun datesAndHours() {
        assertEquals("dwudziestego pierwszego marca dwa tysiące dwudziestego szóstego roku o ósmej zero pięć",
            PolishSpeech.prepare("21.03.2026 r. o 08:05"))
        assertEquals("o drugiej piętnaście", PolishSpeech.prepare("o godz. 02:15"))
        assertEquals("31.02.2026", PolishSpeech.prepare("31.02.2026"))
    }
    @Test fun identifiersAndAcronyms() {
        assertEquals("na przykład e ka gie, B12, https://test.pl/12", PolishSpeech.prepare("np. EKG, B12, https://test.pl/12"))
        assertEquals("zero zero siedem", PolishSpeech.prepare("007"))
    }
    @Test fun badSamplesAreRejected() {
        assertTrue(runCatching { checkVoiceLevel(FloatArray(500)) }.isFailure)
        assertTrue(runCatching { checkVoiceLevel(FloatArray(500) { 1f }) }.isFailure)
        checkVoiceLevel(FloatArray(500) { if (it % 2 == 0) 0.2f else -0.2f })
    }
}
