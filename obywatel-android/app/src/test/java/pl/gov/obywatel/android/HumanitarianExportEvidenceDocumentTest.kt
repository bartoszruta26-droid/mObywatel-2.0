// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanitarianExportEvidenceDocumentTest {
    @Test
    fun createsSeparateAuthorityCopyAndBuyerDeclarationFormsForEachDestination() {
        assertEquals(6, humanitarianExportEvidenceDocumentTypes.size)
        listOf("holy_see", "vatican_city", "aria").forEach { suffix ->
            assertTrue(humanitarianExportEvidenceDocumentTypes.any {
                it.id == "export_customs_import_evidence_$suffix"
            })
            assertTrue(humanitarianExportEvidenceDocumentTypes.any {
                it.id == "export_delivery_declaration_$suffix"
            })
        }
    }

    @Test
    fun customsCopyFormDoesNotClaimTheAppIssuesAuthorityDocuments() {
        val form = humanitarianExportEvidenceDocumentTypes.first {
            it.id == "export_customs_import_evidence_vatican_city"
        }
        assertTrue(form.note.contains("Aplikacja nie wystawia"))
        assertTrue(form.fields.any { it.contains("Oryginalny plik lub obraz") })
    }

    @Test
    fun buyerDeclarationRequiresTheCustomsDocumentReferenceAndReceiptDetails() {
        val form = humanitarianExportEvidenceDocumentTypes.first {
            it.id == "export_delivery_declaration_aria"
        }
        assertTrue(form.fields.any { it.contains("Numer i data dokumentu administracji celnej") })
        assertTrue(form.fields.any { it.contains("Dokładny adres miejsca przeznaczenia") })
        assertTrue(form.fields.any { it.contains("Podpis nabywcy") })
        assertTrue(form.note.contains("nie jest dokumentem administracji celnej"))
    }
}
