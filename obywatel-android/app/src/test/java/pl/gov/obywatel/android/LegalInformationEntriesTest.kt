// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalInformationEntriesTest {
    @Test fun allElevenLegalTopicsHaveUniqueMenuEntries() {
        val expected = setOf("legal_information", "identity_evidence_guide", "vat", "non_parliamentary_mandate",
            "civic_protection_audit", "mandate_competency", "mandate_statute", "clergy_office",
            "public_authority_pfc", "pfc_legal_framework_summary", "detailed_pfc_model")
        assertEquals(11, legalInformationEntries.size)
        assertEquals(expected, legalInformationEntries.map { it.id }.toSet())
        assertEquals("legal_information", legalInformationEntries.first().id)
        assertTrue(legalInformationEntries.all { it.title.isNotBlank() && it.subtitle.isNotBlank() && it.pageTitle.isNotBlank() })
    }
}
