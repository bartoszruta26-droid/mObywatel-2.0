// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class DevelopmentMenuPlanTest {
    @Test fun catalogHasUniqueStableKeysAndAllMasterGroups() {
        val sections = DevelopmentMenuPlan.sections
        assertEquals(12, sections.size)
        assertEquals((0..11).map { "MASTER-" + it.toString().padStart(2, '0') }.toSet(),
            sections.map { it.masterId }.toSet())
        val entries = sections.flatMap { it.entries }
        assertEquals(242, entries.size)
        assertEquals(listOf(8, 16, 18, 23, 16, 19, 23, 30, 14, 40, 20, 15), sections.map { it.entries.size })
        sections.forEachIndexed { index, section ->
            val prefix = "MENU-" + index.toString().padStart(2, '0') + "-"
            assertEquals(section.masterId, "MASTER-" + index.toString().padStart(2, '0'))
            assertEquals(section.entries.indices.map { prefix + (it + 1).toString().padStart(2, '0') }, section.entries.map { it.id })
            assertTrue(section.entries.all { it.masterId == section.masterId })
        }
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.title.isNotBlank() })
    }

    @Test fun searchIsCaseInsensitiveAndDoesNotMutateSource() {
        val all = DevelopmentMenuPlan.sections.flatMap { it.entries }
        val pending = DevelopmentMenuPlan.filtered("").flatMap { it.entries }
        assertEquals(all.size - 85, pending.size)
        assertTrue(DevelopmentMenuPlan.filtered("MENU-09-01").isEmpty())
        assertTrue(DevelopmentMenuPlan.filtered("MASTER-07").flatMap { it.entries }.none { it.id == "MENU-07-03" })
        assertTrue(DevelopmentMenuPlan.pending.all { it.entries.isNotEmpty() })
        assertTrue(AndroidIntegrationPlan.pending.all { it.capabilities.isNotEmpty() })
        val android = AndroidIntegrationPlan.pending.flatMap { it.capabilities }
        assertEquals(AndroidIntegrationPlan.capabilities.size - 37, android.size)
        assertFalse(android.any { it.id == "pdf_sign" })
        assertFalse(android.any { it.id == "share_multiple" })
        val result = DevelopmentMenuPlan.filtered("  imap  ").flatMap { it.entries }
        assertTrue(result.isNotEmpty())
        assertTrue(result.any { it.title.contains("IMAP") })
        assertTrue(DevelopmentMenuPlan.filtered("nieistniejacy-test-999").isEmpty())
        assertEquals(all, DevelopmentMenuPlan.sections.flatMap { it.entries })
    }

    @Test fun entriesAreInformationalAndLookupRejectsUnknownIds() {
        val entries = DevelopmentMenuPlan.sections.flatMap { it.entries }
        assertTrue(entries.all { DevelopmentMenuPlan.find(it.id) == it })
        assertNull(DevelopmentMenuPlan.find("unknown"))
        assertEquals("Plan / do weryfikacji", DevelopmentMenuPlan.status)
    }
}
