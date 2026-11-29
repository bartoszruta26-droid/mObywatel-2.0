// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalDocumentContentTest {
    private val legalJson: String by lazy {
        val candidates = listOf(
            File("src/main/assets/content/legal_reference_texts.json"),
            File("obywatel-android/app/src/main/assets/content/legal_reference_texts.json")
        )
        candidates.firstOrNull { it.isFile }?.readText(Charsets.UTF_8)
            ?: error("Nie znaleziono jawnego katalogu legal_reference_texts.json")
    }

    @Test
    fun pfcRegulationContainsAllExpectedChapters() {
        assertTrue(legalJson.contains("§ 17. Cel rehabilitacyjno-opiekuńczy"))
        assertTrue(legalJson.contains("§ 19. Samodzielne ustanowienie Projektu i funkcji Dyspozytora"))
        assertTrue(legalJson.contains("§ 22. Zasada zachowania rozróżnień prawnych"))
    }

    @Test
    fun entrustmentDocumentContainsFullSourceTerms() {
        assertTrue(ENTRUSTMENT_DOCUMENT_TEXT.contains("Podmiot powierzający środki"))
        assertTrue(ENTRUSTMENT_DOCUMENT_TEXT.contains("rachunek"))
        assertTrue(ENTRUSTMENT_DOCUMENT_TEXT.contains("rozliczenie"))
    }

    @Test
    fun detailedPfcModelPreservesFullLegalAnalysis() {
        assertTrue(legalJson.length > 100_000)
        assertTrue(legalJson.contains("art. 29 ust. 3"))
        assertTrue(legalJson.contains("art. 43 ustawy o finansach publicznych"))
        assertTrue(legalJson.contains("Art. 104"))
    }

    @Test
    fun companyAgreementContainsPaidModelAndAllThreeAnnexes() {
        assertTrue(COMPANY_FINANCING_AGREEMENT_TEXT.contains("Nie jest to darowizna"))
        assertTrue(COMPANY_FINANCING_AGREEMENT_TEXT.contains("§ 9. Wynagrodzenie Dyspozytora i rozliczenia podatkowe"))
        assertTrue(COMPANY_FINANCING_AGREEMENT_TEXT.contains("Załącznik nr 1 – Uzasadnienie gospodarcze"))
        assertTrue(COMPANY_FINANCING_AGREEMENT_TEXT.contains("Załącznik nr 2 – Plan działań"))
        assertTrue(COMPANY_FINANCING_AGREEMENT_TEXT.contains("Załącznik nr 3 – Plan finansowania"))
        assertTrue(COMPANY_FINANCING_AGREEMENT_TEXT.contains("Uzupełniona lista kontrolna przed podpisaniem"))
    }

    @Test
    fun clergyLegalInformationExplainsCommunityModelAndSeparatesItFromStateLaw() {
        assertTrue(legalJson.contains("35. roku życia"))
        assertTrue(legalJson.contains("16. roku życia"))
        assertTrue(legalJson.contains("nie są przedstawiane jako powszechnie obowiązujące", ignoreCase = true))
        assertTrue(legalJson.contains("biskupa tytularnego"))
    }

    @Test
    fun pfcLegalInformationContainsLegalFrameworkButNotEditableContractText() {
        assertTrue(legalJson.contains("art. 29"))
        assertTrue(legalJson.contains("art. 126–127", ignoreCase = true))
        assertTrue(legalJson.contains("nie przyznaje dotacji"))
        assertFalse(legalJson.contains("Załącznik nr 1"))
    }

    @Test
    fun pfcFormsAreEditableCatalogDocumentsWithPreviewFields() {
        val ids = setOf("pfc_regulation_project", "pfc_funds_entrustment", "pfc_grant_application", "pfc_grant_settlement", "company_financing_agreement")
        ids.forEach { id ->
            val type = officialDocTypes.single { it.id == id }
            assertTrue("Brak pól formularza: $id", type.fields.isNotEmpty())
            assertTrue("Brak wizualnych pól dokumentu: $id", officialGraphicDocumentFields(id).isNotEmpty())
        }
        assertTrue(officialDocTypes.single { it.id == "pfc_grant_application" }.fields.any { it.contains("Wnioskowana kwota") })
        assertTrue(officialDocTypes.single { it.id == "pfc_grant_settlement" }.fields.any { it.contains("Zestawienie wydatków") })
    }

    @Test
    fun longLegalTextsAreLoadedFromJsonInsteadOfKotlinConstants() {
        assertTrue(legalJson.length > 200_000)
        assertTrue(COMPANY_FINANCING_AGREEMENT_TEXT.toByteArray(Charsets.UTF_8).size < 65_535)
        val sourceRoots = listOf(
            File("src/main/java/pl/gov/obywatel/android"),
            File("obywatel-android/app/src/main/java/pl/gov/obywatel/android")
        )
        val sourceRoot = sourceRoots.firstOrNull { it.isDirectory }
            ?: error("Nie znaleziono katalogu źródeł Kotlin")
        val sourceCandidates = listOf(
            "LegalInformationText.kt",
            "NonParliamentaryMandateText.kt",
            "NonParliamentaryMandateGovernanceText.kt",
            "PublicAuthorityPfcInterpretationText.kt",
            "DetailedPfcModelText.kt",
            "FundRegulationText.kt"
        ).map { File(sourceRoot, it) }
        assertTrue(sourceCandidates.all { it.isFile && it.length() < 1_000L })
    }

    @Test
    fun generalLegalInformationAndPfcRegulationHaveSeparateJsonEntries() {
        assertTrue(legalJson.contains("\"legal_information\""))
        assertTrue(legalJson.contains("\"pfc_legal_framework\""))
    }

    @Test
    fun nonParliamentaryMandateCompetencyAndStatuteAreAvailableAsSeparateLegalTiles() {
        assertTrue(legalJson.contains("Powołanie osobiste"))
        assertTrue(legalJson.contains("mandat ustawowy"))
        assertTrue(legalJson.contains("KOMPETENCJE WYMAGAJĄCE WYRAŹNEJ PODSTAWY USTAWOWEJ"))
        assertTrue(legalJson.contains("Projekt statutu"))
        assertTrue(legalJson.contains("§ 17. Podstawowe reguły finansowania"))
        assertTrue(legalJson.contains("§ 23. Odpowiedzialność"))
        assertTrue(legalJson.toByteArray(Charsets.UTF_8).size > 65_535)
    }

    @Test
    fun nonParliamentaryMandateExplainsDifferenceFromParliamentaryMandate() {
        assertTrue(legalJson.contains("STATUS PRAWNY POWOŁANIA I MANDATU"))
        assertTrue(legalJson.contains("nie ustanawiają odrębnego mandatu nieparlamentarnego"))
    }
}
