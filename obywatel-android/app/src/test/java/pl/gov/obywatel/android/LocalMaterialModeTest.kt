// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class LocalMaterialModeTest {
    @Test fun fragmentsPreserveTextAndUnicode() {
        val text = "a".repeat(1599) + "📚" + "Łódź ".repeat(600)
        val parts = materialFragments(text)
        assertEquals(text, parts.joinToString(""))
        assertTrue(parts.all { it.length in 1..1600 && !it.last().isHighSurrogate() && !it.first().isLowSurrogate() })
        assertTrue(materialFragments("").isEmpty())
    }

    @Test fun eachModeFitsTheLocalBudget() {
        val input = "ż".repeat(1600)
        for (mode in LocalMaterialMode.entries) {
            assertNull(mode.prompt("  "))
            assertNull(mode.prompt("x".repeat(2001)))
            val prompt = requireNotNull(mode.prompt(input))
            assertTrue(prompt.endsWith(input))
            assertTrue(prompt.length <= 2000)
        }
    }
}
