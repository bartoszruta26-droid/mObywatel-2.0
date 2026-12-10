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
        assertTrue(entries.size >= 100)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.title.isNotBlank() })
    }

    @Test fun searchIsCaseInsensitiveAndDoesNotMutateSource() {
        val all = DevelopmentMenuPlan.sections.flatMap { it.entries }
        assertEquals(all, DevelopmentMenuPlan.filtered("").flatMap { it.entries })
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
