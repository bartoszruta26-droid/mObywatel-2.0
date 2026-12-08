// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PrivateSourceRecordsTest {
    @Test fun ministryRecordIsOnDashboardWithAttributedDefaults() {
        assertEquals("dashboard", defaultDocumentPlacements[MINISTRY_RECORD_ID])
        assertEquals("Służba kościelna", documentVisibilityGroup(MINISTRY_RECORD_ID))
        assertTrue(ministryRecord.title.contains("oświadczenie własne"))
        assertTrue(ministryRecord.defaults.getValue("f4").startsWith("Wyrażam przekonanie"))
        assertNull(ministryRecord.defaults["f6"])
        assertFalse(ministryRecord.fields.any { it.contains("Dokument źródłowy nominacji") })
        assertNull(ministryRecord.defaults["f0"])
        assertTrue(ministryRecord.note.contains("nie legitymacja wydana przez Stolicę Apostolską"))
    }
    @Test fun nationalityDeclarationsDoNotCreateLegalStatus() {
        assertTrue(privateSourceRecord("migration_stateless_declaration")!!.note.contains("nie ustanawia bezpaństwowości"))
        assertTrue(privateSourceRecord("migration_renunciation_application")!!.note.contains("nie powoduje utraty"))
        assertTrue(privateSourceRecord("migration_self_created_community")!!.note.contains("nie jest nabyciem obywatelstwa"))
    }
    @Test fun migrationRecordsAreVisibleInDedicatedGroupAndNotCredentialTemplates() {
        assertEquals(31, migrationSourceRecords.size)
        assertEquals(1, documentVisibilityGroupOrder.count { it == MIGRATION_GROUP })
        val ids = migrationSourceRecords.map { it.id }.toSet()
        assertEquals(31, ids.size)
        assertEquals(ids, documentDisplayOptions.filter { documentVisibilityGroup(it.first) == MIGRATION_GROUP }.map { it.first }.toSet())
        privateSourceRecords.forEach { record ->
            assertEquals(1, documentDisplayOptions.count { it.first == record.id })
            assertEquals(DocumentRouteType.DOCUMENT, DocumentRouteRegistry.find(record.id)?.type)
            assertFalse(officialGraphicDocumentTargets().any { it.first == record.id })
        }
        migrationSourceRecords.forEach { record ->
            assertEquals("hidden", defaultDocumentPlacements[record.id])
            assertTrue(record.defaults.isEmpty())
            assertTrue(record.title.endsWith("ewidencja"))
        }
    }
}
