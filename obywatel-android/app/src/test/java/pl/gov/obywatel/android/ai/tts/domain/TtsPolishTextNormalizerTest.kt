// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TtsPolishTextNormalizerTest {
    @Test
    fun expandsOnlyExplicitlySupportedPolishAbbreviations() {
        val result = TtsPolishTextNormalizer.normalize(
            "Wyniki, m.in. ciśnienie, np. 120/80, tzn. wartości pomiaru itd."
        )
        assertEquals(
            "Wyniki, między innymi ciśnienie, na przykład 120/80, to znaczy wartości pomiaru i tak dalej",
            result.text
        )
    }

    @Test
    fun preservesUnknownAbbreviationsNamesNumbersAndPunctuation() {
        val source = "dr n. med. Anna Kowalska, ul. Łąkowa 7, 12.05.2026, 5 mg."
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test
    fun preservesPolishDiacriticsAndAppliesSimpleSourceCasing() {
        assertEquals(
            "Między innymi Łódź; NA PRZYKŁAD żółć.",
            TtsPolishTextNormalizer.normalize("M.in. Łódź; NP. żółć.").text
        )
    }

    @Test
    fun mapsExpandedPhraseToCompleteAbbreviationSourceRange() {
        val source = "A np. B"
        val result = TtsPolishTextNormalizer.normalize(source)
        val phraseStart = result.text.indexOf("na przykład")
        val mapped = result.sourceRangeForOutput(phraseStart, phraseStart + "na przykład".length)
        assertEquals(source.indexOf("np."), mapped.first)
        assertEquals(source.indexOf("np.") + "np.".length, mapped.last + 1)
    }

    @Test
    fun unchangedRunsKeepExactUtf16SourceOffsets() {
        val source = "Łódź 😀 np. test"
        val result = TtsPolishTextNormalizer.normalize(source)
        val suffixStart = result.text.indexOf(" test")
        val mapped = result.sourceRangeForOutput(suffixStart, result.text.length)
        assertEquals(source.indexOf(" test"), mapped.first)
        assertEquals(source.length, mapped.last + 1)
    }

    @Test
    fun doesNotExpandAbbreviationInsideAnotherWord() {
        val source = "xnp. oraz np. przykład"
        assertEquals("xnp. oraz na przykład przykład", TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test
    fun rejectsMalformedUtf16() {
        assertThrows(IllegalArgumentException::class.java) {
            TtsPolishTextNormalizer.normalize("tekst\uD800")
        }
    }

    @Test
    fun emptyInputProducesNoMappings() {
        val result = TtsPolishTextNormalizer.normalize("")
        assertEquals("", result.text)
        assertEquals(emptyList<TtsTextSourceMapping>(), result.mappings)
    }
}
