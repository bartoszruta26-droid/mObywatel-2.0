// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ConstructionEvidenceCatalogTest {
    @Test fun recordsAreRegisteredWithUniqueIdsAndEditableFields() {
        val records = constructionEvidenceDocumentTypes
        assertEquals(51, records.size)
        assertEquals(records.size, records.map { it.id }.toSet().size)
        records.forEach { record ->
            assertEquals(1, officialDocTypes.count { it.id == record.id })
            assertTrue(documentDisplayOptions.any { it.first == record.id })
            assertNotNull(DocumentRouteRegistry.find(record.id))
            assertEquals("służba budownictwu", documentVisibilityGroup(record.id))
            assertTrue(officialGraphicDocumentFields(record.id).isNotEmpty())
            assertTrue(record.note.contains("Prywatna ewidencja"))
            assertTrue(record.note.contains("nie jest urzędowym formularzem"))
            assertTrue(record.fields.any { it.contains("Status dowodu") })
        }
    }
    @Test fun constructionGroupIsDeclaredOnceAndContainsOnlyConstructionRecords() {
        val group = "służba budownictwu"
        assertEquals(1, documentVisibilityGroupOrder.count { it == group })
        val expected = constructionEvidenceDocumentTypes.map { it.id }.toSet()
        val actual = documentDisplayOptions.filter { documentVisibilityGroup(it.first) == group }.map { it.first }.toSet()
        assertEquals(expected, actual)
    }

    @Test fun forestAndPossessionRecordsDoNotAssumeExemptions() {
        val records = constructionEvidenceDocumentTypes.associateBy { it.id }
        fun note(id: String) = requireNotNull(records["construction_" + id]).note
        assertTrue(note("forest_health_need").contains("Nie stanowi zwolnienia"))
        assertTrue(note("gazebo_pair").contains("2 na każde 500"))
        assertTrue(note("porch_orangery").contains("wymagane zgłoszenie"))
        assertTrue(note("chapel").contains("nie staje się małą architekturą"))
        assertTrue(note("pond").contains("przy budynku jednorodzinnym"))
        assertTrue(note("adverse_possession_application").contains("20 lat"))
        assertTrue(note("adverse_possession_application").contains("30 lat"))
        assertTrue(note("grill").contains("100 m"))
        assertTrue(note("wall").contains("0,80 m"))
    }

    @Test fun professionalExceptionsDoNotConferAuthority() {
        val professor = constructionEvidenceDocumentTypes.single { it.id == "construction_geo_professor" }
        assertTrue(professor.note.contains("art. 45g", ignoreCase = true) || professor.note.contains("45g"))
        assertTrue(professor.note.contains("nie nadaje uprawnień automatycznie"))
        val foreign = constructionEvidenceDocumentTypes.single { it.id == "construction_foreign_qualification" }
        assertTrue(foreign.note.contains("nie dowodzi uprawnień"))
        assertTrue(foreign.fields.any { it.contains("uznania w Polsce") })
    }
}
