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

    private fun legalText(key: String): String {
        val marker = "\"$key\": "
        val markerIndex = legalJson.indexOf(marker)
        require(markerIndex >= 0) { "Brak klucza JSON: $key" }
        val start = legalJson.indexOf('"', markerIndex + marker.length)
        require(start >= 0) { "Brak wartości JSON: $key" }
        val result = StringBuilder()
        var i = start + 1
        while (i < legalJson.length) {
            val c = legalJson[i++]
            if (c == '"') return result.toString()
            if (c != '\\') {
                result.append(c)
                continue
            }
            require(i < legalJson.length) { "Niepełna sekwencja ucieczki JSON: $key" }
            when (val escaped = legalJson[i++]) {
                'n' -> result.append('\n')
                'r' -> result.append('\r')
                't' -> result.append('\t')
                'b' -> result.append('\b')
                'f' -> result.append('\u000C')
                '"', '\\', '/' -> result.append(escaped)
                'u' -> {
                    require(i + 4 <= legalJson.length)
                    result.append(legalJson.substring(i, i + 4).toInt(16).toChar())
                    i += 4
                }
                else -> error("Nieznana sekwencja JSON: $escaped")
            }
        }
        error("Niedomknięty tekst JSON: $key")
    }

    @Test
    fun pfcRegulationContainsAllExpectedChapters() {
        val text = legalText("pfc_legal_framework")
        assertTrue(text.contains("§ 17. Cel rehabilitacyjno-opiekuńczy"))
        assertTrue(text.contains("§ 19. Samodzielne ustanowienie Projektu i funkcji Dyspozytora"))
        assertTrue(text.contains("§ 22. Zasada zachowania rozróżnień prawnych"))
    }

    @Test
    fun entrustmentDocumentContainsFullSourceTerms() {
        val text = legalText("entrustment_document")
        assertTrue(text.contains("Podmiot powierzający środki"))
        assertTrue(text.contains("rachunek"))
        assertTrue(text.contains("rozliczenie"))
    }

    @Test
    fun detailedPfcModelPreservesFullLegalAnalysis() {
        val text = legalText("detailed_pfc_model")
        assertTrue(text.length > 100_000)
        assertTrue(text.contains("art. 29 ust. 3"))
        assertTrue(text.contains("art. 43 ustawy o finansach publicznych"))
        assertTrue(text.contains("Art. 104"))
    }

    @Test
    fun companyAgreementContainsPaidModelAndAllThreeAnnexes() {
        val text = legalText("company_financing_agreement")
        assertTrue(text.contains("Nie jest to darowizna"))
        assertTrue(text.contains("§ 9. Wynagrodzenie Dyspozytora i rozliczenia podatkowe"))
        assertTrue(text.contains("Załącznik nr 1 – Uzasadnienie gospodarcze"))
        assertTrue(text.contains("Załącznik nr 2 – Plan działań"))
        assertTrue(text.contains("Załącznik nr 3 – Plan finansowania"))
        assertTrue(text.contains("Uzupełniona lista kontrolna przed podpisaniem"))
    }

    @Test
    fun clergyLegalInformationExplainsCommunityModelAndSeparatesItFromStateLaw() {
        val text = legalText("clergy_office")
        assertTrue(text.contains("35. roku życia"))
        assertTrue(text.contains("16. roku życia"))
        assertTrue(text.contains("nie są przedstawiane jako powszechnie obowiązujące", ignoreCase = true))
        assertTrue(text.contains("biskupa tytularnego"))
    }

    @Test
    fun pfcLegalInformationContainsLegalFrameworkButNotEditableContractText() {
        val text = legalText("pfc_legal_framework_summary")
        assertTrue(text.contains("art. 29"))
        assertTrue(text.contains("art. 126–127", ignoreCase = true))
        assertTrue(text.contains("nie przyznaje dotacji"))
        assertFalse(text.contains("Załącznik nr 1"))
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
        assertTrue(legalJson.length > 300_000)
        assertTrue(legalJson.toByteArray(Charsets.UTF_8).size > 65_535)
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
            "FundRegulationText.kt",
            "CompanyFinancingAgreementText.kt",
            "EntrustmentDocumentText.kt"
        ).map { File(sourceRoot, it) }
        assertTrue(sourceCandidates.all { it.isFile && it.length() < 1_000L })
    }

    @Test
    fun generalLegalInformationAndPfcRegulationHaveSeparateJsonEntries() {
        assertTrue(legalText("legal_information").isNotBlank())
        assertTrue(legalText("pfc_legal_framework").isNotBlank())
    }

    @Test
    fun nonParliamentaryMandateCompetencyAndStatuteAreAvailableAsSeparateLegalTiles() {
        val competency = legalText("mandate_competency")
        val statute = legalText("mandate_statute")
        assertTrue(competency.contains("Powołanie osobiste"))
        assertTrue(competency.contains("mandat ustawowy", ignoreCase = true))
        assertTrue(competency.contains("KOMPETENCJE WYMAGAJĄCE WYRAŹNEJ PODSTAWY USTAWOWEJ"))
        assertTrue(statute.contains("Projekt statutu"))
        assertTrue(statute.contains("§ 17. Podstawowe reguły finansowania"))
        assertTrue(statute.contains("§ 23. Odpowiedzialność"))
    }

    @Test
    fun nonParliamentaryMandateExplainsDifferenceFromParliamentaryMandate() {
        val text = legalText("non_parliamentary_mandate")
        assertTrue(text.contains("STATUS PRAWNY POWOŁANIA I MANDATU"))
        assertTrue(text.contains("nie ustanawiają odrębnego mandatu nieparlamentarnego"))
    }

    @Test
    fun unAndWhoParticipationDocumentsAreVisibleEditableForms() {
        val ids = setOf(
            "un_ecosoc_consultative_status_application",
            "un_dgc_association_application",
            "un_event_adhoc_accreditation_request",
            "un_ecosoc_written_statement",
            "un_ecosoc_oral_statement_request",
            "ohchr_special_procedures_submission",
            "who_civil_society_engagement_request",
            "un_individual_civil_society_submission"
        )
        ids.forEach { id ->
            val type = officialDocTypes.single { it.id == id }
            assertTrue("Brak pól formularza: $id", type.fields.isNotEmpty())
            assertTrue("Brak pól dokumentu graficznego: $id", officialGraphicDocumentFields(id).isNotEmpty())
        }
        val ecosoc = officialDocTypes.single { it.id == "un_ecosoc_consultative_status_application" }
        assertTrue(ecosoc.fields.any { it.contains("co najmniej dwóch lat") })
        val oral = officialDocTypes.single { it.id == "un_ecosoc_oral_statement_request" }
        assertTrue(oral.fields.any { it.contains("limit czasu") })
        val ohchr = officialDocTypes.single { it.id == "ohchr_special_procedures_submission" }
        assertTrue(ohchr.fields.any { it.contains("chronologia") })
    }

    @Test
    fun foundationAndSelfOrganizationLegalInformationSeparatesDeclarationsFromLegalStatus() {
        val text = legalText("foundation_ngo_and_self_organization")
        assertTrue(text.contains("FUNDACJA, ORGANIZACJA POZARZĄDOWA"))
        assertTrue(text.contains("Nie tworzy jednak automatycznie nowej osoby prawnej"))
        assertTrue(text.contains("co najmniej dwóch lat"))
        assertTrue(text.contains("statusu konsultacyjnego ECOSOC"))
    }

    @Test
    fun catholicUniversityGuideCoversFoundingAndLimits() {
        val guide = legalText("catholic_university_legal_framework")
        listOf("Art. 8 ust. 1", "Art. 7 ust. 1 pkt 8", "Art. 23", "Ex corde Ecclesiae", "Kan. 808", "Professor Extraordinarius Instituti", "WOLONTARIAT", "§ 6 ust. 2", "§ 8–9", "nie państwowy tytuł naukowy").forEach { marker ->
            assertTrue("Brak: $marker", guide.contains(marker))
        }
        assertTrue(guide.contains("nie potwierdza posiadania takiej kompetencji"))
    }

    @Test
    fun catholicUniversityGuideSeparatesPersonalCompetenceAndLegalAuthority() {
        val guide = legalText("catholic_university_legal_framework")
        listOf("INDYWIDUALNA INICJATYWA KATOLICKA", "competens auctoritas ecclesiastica",
            "suprema auctoritas Ecclesiae", "Art. 2 § 2", "Art. 3 § 3",
            "Faktycznie nabyte kompetencje", "Samostanowienie", "Kan. 808",
            "Nie ustalono, że sama przynależność wyznaniowa").forEach { marker ->
            assertTrue("Brak: $marker", guide.contains(marker))
        }
    }

    @Test
    fun instituteProfessorGuideExplainsIndividualStateTitleProcedure() {
        val guide = legalText("catholic_university_legal_framework")
        listOf("PROFESOR NADZWYCZAJNY INSTYTUTU A INDYWIDUALNY WNIOSEK",
            "art. 227 ust. 2", "kategorii naukowej B+, A lub A+",
            "pięciu recenzentów", "21 dni", "art. 230 ust. 1",
            "Nie rozciąga się automatycznie na wszystkie kościelne instytuty naukowe",
            "Pozytywna ocena RDN nie jest jeszcze aktem nadania tytułu").forEach { marker ->
            assertTrue("Brak: $marker", guide.contains(marker))
        }
    }
    @Test
    fun civicProtectionAuditSeparatesCitizenRightsFromPolicePowers() {
        val text = legalText("civic_protection_audit")
        assertTrue(text.length > 57_000)
        assertTrue(text.contains("STANOWISKO USTROJOWE PROJEKTU"))
        assertTrue(text.contains("OCENA PRAWA OBOWIĄZUJĄCEGO"))
        assertTrue(text.contains("Art. 7 wyklucza domniemanie kompetencji władczych"))
        assertTrue(text.contains("Art. 243 § 2"))
        assertTrue(text.contains("niezwłocznego oddania osoby Policji"))
        assertTrue(text.contains("Art. 45 § 2 KPW"))
        assertTrue(text.contains("Art. 231b § 1"))
        assertTrue(text.contains("nie jest równoznaczna z mianowaniem", ignoreCase = true))
        assertTrue(text.contains("Nie jest to prawo do dowolnego przetrzymywania"))
        assertTrue(text.contains("22. WDROŻENIE I OGRANICZENIA"))
        assertTrue(text.contains("23. WYSTĘPOWANIE PRZED SĄDEM W INTERESIE SPOŁECZNYM"))
        assertTrue(text.contains("Art. 90–91 KPK"))
        assertTrue(text.contains("Art. 27 § 2 KPW"))
        assertTrue(text.contains("art. 56a KPW"))
        assertTrue(text.contains("24. ZWROT UZASADNIONYCH KOSZTÓW INTERWENCJI OBYWATELSKIEJ"))
        assertTrue(text.contains("art. 753 § 2"))
        assertTrue(text.contains("Art. 45 ustawy o działalności pożytku publicznego"))
        assertTrue(text.contains("art. 95 § 1 KPW"))
        assertTrue(text.contains("postulat autorski, nie istniejący w prawie rodzaj mandatu"))
        assertTrue(text.contains("Nie wolno uzależniać pomocy, zwolnienia osoby ujętej"))
        assertTrue(text.contains("26. ŹRÓDŁA UZUPEŁNIENIA I WNIOSKI"))
        assertTrue(text.contains("23.2.1. Materialny charakter oskarżycielski i obronny a status procesowy"))
        assertTrue(text.contains("Art. 167 KPK"))
        assertTrue(text.contains("nie przekształca przedstawiciela społecznego w oskarżyciela publicznego ani obrońcę"))
        assertTrue(text.contains("27. WZÓR CYWILNEGO WNIOSKU O ZWROT KOSZTÓW INTERWENCJI SPOŁECZNEJ"))
        assertTrue(text.contains("Dokument prywatny – nie jest mandatem karnym, grzywną ani decyzją urzędową."))
        assertTrue(text.contains("nie tworzy samoistnie obowiązku zapłaty"))
        assertTrue(text.contains("23.3.1. Art. 45 § 2 KPK i art. 17 § 3–4 KPW"))
        assertTrue(text.contains("Art. 17 § 4 KPW przewiduje możliwość nadania przez Radę Ministrów"))
        assertTrue(text.contains("szczególna podstawa ustawowa przyznająca kompetencję"))
        assertTrue(text.contains("Art. 5 § 1 pkt 9 KPW i art. 17 § 1 pkt 9 KPK"))
        assertTrue(text.contains("Nie potwierdzono istnienia rozporządzenia"))
        assertTrue(text.contains("Prawo do ujęcia obywatelskiego pozostaje odrębnym uprawnieniem"))
        assertTrue(text.contains("23.3.2. Kontrola obywatelska, kontrola państwowa i legitymacja do wniesienia wniosku o ukaranie"))
        assertTrue(text.contains("Art. 202 ust. 1 Konstytucji"))
        assertTrue(text.contains("Art. 25 § 1 KPW uzależnia status pokrzywdzonego"))
        assertTrue(text.contains("Art. 27 § 1: pokrzywdzony"))
        assertTrue(text.contains("Art. 27 § 2: w pozostałych sprawach"))
        assertTrue(text.contains("W tym trybie występuje jako oskarżyciel posiłkowy, nie publiczny."))
        assertTrue(text.contains("28. SAMOSTANOWIENIE, DOBROWOLNE NAPRAWIENIE SZKODY I WNIOSEK O UKARANIE"))
        assertTrue(text.contains("Wniosek o ukaranie jest skargą procesową"))
        assertTrue(text.contains("Art. 58 § 1 KPW"))
        assertTrue(text.contains("Art. 353¹ KC"))
        assertTrue(text.contains("sama ugoda lub zapłata nie powoduje automatycznego umorzenia"))
        assertTrue(text.contains("Nie wolno wiązać zapłaty ze zwolnieniem osoby ujętej"))
        assertTrue(text.contains("29. OBYWATEL JAKO UCZESTNIK SPRAWOWANIA WŁADZY ZWIERZCHNIEJ NARODU"))
        assertTrue(text.contains("30. OSOBOWE PIASTOWANIE ORGANU WŁADZY PAŃSTWOWEJ"))
        assertTrue(text.contains("31. STAŁE I CZASOWE PEŁNIENIE FUNKCJI PUBLICZNEJ"))
        assertTrue(text.contains("32. SPOŁECZNA SŁUŻBA OCHRONNA W RELACJI DO MANDATU"))
        assertTrue(text.contains("godności Posła z Powołania z mandatem nieparlamentarnym"))
        assertTrue(text.contains("Nie należy automatycznie wykluczać statusu funkcjonariusza"))
        assertTrue(text.contains("Brak stałej funkcji nie wyklucza zastosowania ochrony ustawowej"))
        assertTrue(text.contains("Nie ograniczać też ustawowych praw osoby tylko z powodu braku dokumentu projektowego"))
        assertTrue(legalText("non_parliamentary_mandate").contains("rozdziały 29–32 (civic_protection_audit)"))
        assertTrue(legalText("legal_information").contains("rozdziały 29–32 (civic_protection_audit)"))
        assertTrue(legalText("public_authority_pfc").contains("rozdziały 29–32 (civic_protection_audit)"))
    }

}
