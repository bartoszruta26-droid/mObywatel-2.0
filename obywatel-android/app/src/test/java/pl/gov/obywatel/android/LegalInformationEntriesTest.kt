// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalInformationEntriesTest {
    @Test fun allThirteenLegalTopicsHaveUniqueMenuEntries() {
        val expected = setOf("legal_information", "identity_evidence_guide", "academic_professorship_guide", "catholic_university_legal_framework", "vat", "non_parliamentary_mandate",
            "civic_protection_audit", "mandate_competency", "mandate_statute", "clergy_office",
            "public_authority_pfc", "pfc_legal_framework_summary", "detailed_pfc_model")
        assertEquals(13, legalInformationEntries.size)
        assertEquals(expected, legalInformationEntries.map { it.id }.toSet())
        assertEquals("legal_information", legalInformationEntries.first().id)
        assertTrue(legalInformationEntries.all { it.title.isNotBlank() && it.subtitle.isNotBlank() && it.pageTitle.isNotBlank() })
    }

    @Test fun academicProfessorshipGuideContainsLegalDistinctions() {
        val paths = listOf(File("src/main/assets/content/academic_professorship_guide.txt"), File("obywatel-android/app/src/main/assets/content/academic_professorship_guide.txt"))
        val guide = paths.firstOrNull { it.isFile }?.readText(Charsets.UTF_8) ?: error("Brak opracowania o profesurze")
        listOf("Art. 30 ust. 4", "Art. 41 ust. 3", "Art. 116 ust. 2a", "Art. 116 ust. 4 pkt 1", "1.06.2016", "Assoc. Prof.", "mikronacja", "nie nadaje stopnia", "3 000 000 zł", "REGON", "art. 2–3 ustawy o NIP", "Professor Invitatus", "Professor Honorarius", "Professor Extraordinarius", "University of Bristol", "UNISA", "Art. 116 ust. 2a").forEach { assertTrue("Brak: $it", guide.contains(it)) }
    }
}
