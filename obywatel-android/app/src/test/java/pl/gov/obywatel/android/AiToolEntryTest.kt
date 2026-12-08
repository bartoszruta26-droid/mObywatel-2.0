// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AiToolEntryTest {
    @Test fun everyToolHasADistinctRouteAndIcon() {
        assertEquals(6, AiToolEntry.entries.size)
        assertEquals(6, AiToolEntry.entries.map { it.route }.distinct().size)
        assertEquals(6, AiToolEntry.entries.map { it.icon }.distinct().size)
        AiToolEntry.entries.forEach { assertEquals(it, AiToolEntry.fromRoute(it.route)) }
        assertNull(AiToolEntry.fromRoute(null))
        assertNull(AiToolEntry.fromRoute("unknown"))
    }
}
