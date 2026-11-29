// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalDocumentContentTest {
    @Test
    fun pfcRegulationContainsAllExpectedChapters() {
        assertTrue(FUND_REGULATION_MARKDOWN.contains("§ 17. Cel rehabilitacyjno-opiekuńczy"))
        assertTrue(FUND_REGULATION_MARKDOWN.contains("§ 19. Samodzielne ustanowienie Projektu i funkcji Dyspozytora"))
        assertTrue(FUND_REGULATION_MARKDOWN.contains("§ 22. Zasada zachowania rozróżnień prawnych"))
    }

    @Test
    fun entrustmentDocumentContainsFullSourceTerms() {
        assertTrue(ENTRUSTMENT_DOCUMENT_TEXT.contains("Podmiot powierzający środki"))
        assertTrue(ENTRUSTMENT_DOCUMENT_TEXT.contains("rachunek"))
        assertTrue(ENTRUSTMENT_DOCUMENT_TEXT.contains("rozliczenie"))
    }

    @Test
    fun detailedPfcModelPreservesFullLegalAnalysis() {
        assertTrue(DETAILED_PFC_MODEL_TEXT.length > 100_000)
        assertTrue(DETAILED_PFC_MODEL_TEXT.contains("art. 29 ust. 3"))
        assertTrue(DETAILED_PFC_MODEL_TEXT.contains("art. 43 ustawy o finansach publicznych"))
        assertTrue(DETAILED_PFC_MODEL_TEXT.contains("Art. 104"))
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
        assertTrue(CLERGY_OFFICE_INTERPRETATION.contains("35. roku życia"))
        assertTrue(CLERGY_OFFICE_INTERPRETATION.contains("16. roku życia"))
        assertTrue(CLERGY_OFFICE_INTERPRETATION.contains("nie są przedstawiane jako powszechnie obowiązujące", ignoreCase = true))
        assertTrue(CLERGY_OFFICE_INTERPRETATION.contains("biskupa tytularnego"))
    }

    @Test
    fun pfcLegalInformationContainsLegalFrameworkButNotEditableContractText() {
        assertTrue(PFC_LEGAL_FRAMEWORK_TEXT.contains("art. 29"))
        assertTrue(PFC_LEGAL_FRAMEWORK_TEXT.contains("art. 126–127", ignoreCase = true))
        assertTrue(PFC_LEGAL_FRAMEWORK_TEXT.contains("nie przyznaje dotacji"))
        assertFalse(PFC_LEGAL_FRAMEWORK_TEXT.contains("Załącznik nr 1"))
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
    fun kotlinStringConstantsStayBelowJvmUtf8ConstantLimit() {
        val limit = 65_535
        assertTrue(FUND_REGULATION_MARKDOWN.toByteArray(Charsets.UTF_8).size < limit)
        assertTrue(COMPANY_FINANCING_AGREEMENT_TEXT.toByteArray(Charsets.UTF_8).size < limit)
        assertTrue(LEGAL_INFORMATION_TEXT.toByteArray(Charsets.UTF_8).size < limit)
        assertTrue(CLERGY_OFFICE_INTERPRETATION.toByteArray(Charsets.UTF_8).size < limit)
        assertTrue(PFC_LEGAL_FRAMEWORK_TEXT.toByteArray(Charsets.UTF_8).size < limit)
    }

    @Test
    fun generalLegalInformationDoesNotDuplicatePfcRegulation() {
        assertFalse(LEGAL_INFORMATION_TEXT.contains("REGULAMIN DOTACJI CELOWYCH — CEL REHABILITACYJNO-OPIEKUŃCZY"))
    }

    @Test
    fun nonParliamentaryMandateCompetencyAndStatuteAreAvailableAsSeparateLegalTiles() {
        assertTrue(NON_PARLIAMENTARY_MANDATE_COMPETENCY_TEXT.contains("Powołanie osobiste"))
        assertTrue(NON_PARLIAMENTARY_MANDATE_COMPETENCY_TEXT.contains("mandat ustawowy"))
        assertTrue(NON_PARLIAMENTARY_MANDATE_COMPETENCY_TEXT.contains("KOMPETENCJE WYMAGAJĄCE WYRAŹNEJ PODSTAWY USTAWOWEJ"))
        assertTrue(NON_PARLIAMENTARY_MANDATE_STATUTE_TEXT.contains("Projekt statutu"))
        assertTrue(NON_PARLIAMENTARY_MANDATE_STATUTE_TEXT.contains("§ 17. Podstawowe reguły finansowania"))
        assertTrue(NON_PARLIAMENTARY_MANDATE_STATUTE_TEXT.contains("§ 23. Odpowiedzialność"))
        assertTrue(NON_PARLIAMENTARY_MANDATE_STATUTE_TEXT.toByteArray(Charsets.UTF_8).size < 65_535)
        assertTrue(NON_PARLIAMENTARY_MANDATE_COMPETENCY_TEXT.toByteArray(Charsets.UTF_8).size < 65_535)
    }

    @Test
    fun nonParliamentaryMandateExplainsDifferenceFromParliamentaryMandate() {
        assertTrue(NON_PARLIAMENTARY_MANDATE_INTERPRETATION.contains("STATUS PRAWNY POWOŁANIA I MANDATU"))
        assertTrue(NON_PARLIAMENTARY_MANDATE_INTERPRETATION.contains("nie ustanawiają odrębnego mandatu nieparlamentarnego"))
    }
}
