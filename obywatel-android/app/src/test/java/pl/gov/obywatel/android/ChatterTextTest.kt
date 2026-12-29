// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ChatterTextTest {
    // Relevant rows and relative merge order from the bundled model's tokenizer.json.
    private val vocab = mapOf(
        "[UNK]" to 1L,
        "[SPACE]" to 2L,
        "[pl]" to 717L,
        "[ru]" to 716L,
        "d" to 17L,
        "z" to 39L,
        "i" to 22L,
        "e" to 18L,
        "ń" to 2365L,
        " " to 728L,
        "o" to 28L,
        "b" to 15L,
        "r" to 31L,
        "y" to 38L,
        "!" to 3L,
        "c" to 16L,
        "s" to 32L,
        "ł" to 782L,
        "m" to 26L,
        "ó" to 412L,
        "j" to 23L,
        "g" to 20L,
        "?" to 13L,
        "ą" to 2361L,
        "ć" to 2364L,
        "ę" to 2360L,
        "ś" to 2363L,
        "ź" to 2366L,
        "ż" to 2362L,
        "й" to 2373L,
        "ё" to 2374L,
        "n" to 27L,
        "́" to 764L,
        "a" to 14L,
        "̨" to 772L,
        "̇" to 773L,
        "и" to 1130L,
        "̆" to 771L,
        "е" to 1127L,
        "̈" to 762L,
        "en" to 50L,
        "mo" to 115L,
        "do" to 134L,
        "ie" to 236L,
        "br" to 243L,
        "♭" to 2430L,
        "€" to 2352L,
        "u" to 34L
    )
    private val ranks = listOf("e n", "m o", "d o", "i e", "b r").withIndex().associate { it.value to it.index }
    private fun ids(text: String, lang: String = "pl") = chatterTextIds(text, lang, ranks) { vocab[it] }

    @Test fun polishProbePreservesAccentWithoutIndex2365() {
        assertEquals(2365L, vocab.getValue("ń"))
        assertEquals(listOf(717L, 17L, 39L, 22L, 50L, 764L), ids("Dzień"))
        val sentence = ids("Dzień dobry! Czy słyszysz mój głos?")
        assertTrue(sentence.all { it in 2L..2351L })
        assertEquals(2, sentence.count { it == 764L })
    }

    @Test fun preservesPolishAndRussianMarksAndBoundsOtherTokens() {
        assertEquals(listOf(717L,14L,772L,16L,764L,18L,772L,782L,27L,764L,28L,764L,32L,764L,39L,764L,39L,773L), ids("ĄĆĘŁŃÓŚŹŻ"))
        assertEquals(ids("Ń"), ids("n\u0301"))
        assertEquals(listOf(716L,1130L,771L,1127L,762L), ids("ЙЁ", "ru"))
        assertEquals(ids("euro"), ids("€"))
        assertEquals(listOf(717L,1L), ids("♭"))
    }
}
