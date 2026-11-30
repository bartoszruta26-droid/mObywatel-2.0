// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class NonParliamentaryMandateInterpretationTest {
    private val legalJson: String by lazy {
        val candidates = listOf(
            File("src/main/assets/content/legal_reference_texts.json"),
            File("obywatel-android/app/src/main/assets/content/legal_reference_texts.json")
        )
        candidates.firstOrNull { it.isFile }?.readText(Charsets.UTF_8)
            ?: error("Nie znaleziono legal_reference_texts.json")
    }

    @Test
    fun interpretationExplainsTheFullOrderOfAppointmentAndService() {
        assertTrue(legalJson.contains("\"non_parliamentary_mandate\""))
        assertTrue(legalJson.length > 12_000)
        assertTrue(legalJson.contains("Powołanie do służby Narodowi"))
        assertTrue(legalJson.contains("PUBLICZNE ŚLUBOWANIE"))
        assertTrue(legalJson.contains("MANDAT NIEPARLAMENTARNY"))
        assertTrue(legalJson.contains("Wybór do Sejmu"))
        assertTrue(legalJson.contains("art. 4"))
        assertTrue(legalJson.contains("art. 104"))
        assertTrue(legalJson.contains("dobro wspólne"))
        assertTrue(legalJson.contains("praw osób trzecich"))
    }

    @Test
    fun publicAuthorityAndPfcInterpretationCoversAppointmentGoalAndFunding() {
        assertTrue(legalJson.contains("\"public_authority_pfc\""))
        assertTrue(legalJson.contains("piastuna organu"))
        assertTrue(legalJson.contains("art. 9 pkt 1"))
        assertTrue(legalJson.contains("państwowego funduszu celowego"))
        assertTrue(legalJson.contains("Dyspozytora Celu"))
        assertTrue(legalJson.contains("wniosek do ministra"))
        assertTrue(legalJson.contains("obywateli"))
        assertTrue(legalJson.contains("Ewidencja powinna oddzielać"))
        assertTrue(legalJson.contains("art. 29"))
    }

    @Test
    fun interpretationHasOfficialLegalSourceReferences() {
        assertTrue(legalJson.contains("\"non_parliamentary_mandate\""))
        assertTrue(legalJson.contains("https://www.sejm.gov.pl/prawo/konst/polski/1.htm"))
        assertTrue(legalJson.contains("https://www.prezydent.pl/prawo/konstytucja-rp/rozdzial-iv-sejm-i-senat"))
        assertTrue(legalJson.contains("D20261282.pdf"))
    }
}
