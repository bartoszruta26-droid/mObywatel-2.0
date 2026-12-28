// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PronunciationTest {
    @Test fun literalAndLongestMatch() {
        val rules = Pronunciation.parse("MRI=em er i\nMRI PL=badanie\nA+B=suma\nsuma=wynik")
        assertEquals("badanie, em er i, AMRI, suma, mri", rules.apply("MRI PL, MRI, AMRI, A+B, mri"))
        assertEquals("MRI", Pronunciation.parse("").apply("MRI"))
    }

    @Test fun rejectsDuplicateAndMissingValues() {
        assertTrue(runCatching { Pronunciation.parse("A=B\nA=C") }.isFailure)
        assertTrue(runCatching { Pronunciation.parse("MRI=") }.isFailure)
    }

    @Test fun measuresRealTimeFactor() {
        assertTrue(synthesisReport(1000, 48000).endsWith("RTF 0,50"))
        assertTrue(synthesisReport(3000, 24000).endsWith("RTF 3,00"))
    }
}
