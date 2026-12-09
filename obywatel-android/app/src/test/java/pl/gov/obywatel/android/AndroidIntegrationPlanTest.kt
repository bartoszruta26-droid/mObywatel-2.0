// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AndroidIntegrationPlanTest {
    @Test fun deferredEntriesAreUniqueAndAiRemainsPriority() {
        val entries = AndroidIntegrationPlan.entries
        assertEquals(20, entries.size)
        assertEquals(entries.size, entries.map { it.id }.toSet().size)
        assertEquals("AI", AndroidIntegrationPlan.developmentPriority)
        assertEquals("W przygotowaniu", AndroidIntegrationPlan.status)
        assertEquals("AI", entries.single { it.id == "AND-17" }.priority)
    }
}
