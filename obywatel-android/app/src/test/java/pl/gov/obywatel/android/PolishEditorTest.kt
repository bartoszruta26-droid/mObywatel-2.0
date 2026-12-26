// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PolishEditorTest {
    @Test fun preserveSourceAndRejectOversizeWithoutClipping() {
        for (mode in PolishEdit.entries) {
            val text = "Zażółć gęślą jaźń. 15:30"
            assertTrue(mode.prompt(text)!!.endsWith(text))
            assertNull(mode.prompt("  "))
            val length = 2000 - mode.prompt("a")!!.length + 1
            assertEquals(2000, mode.prompt("a".repeat(length))!!.length)
            assertNull(mode.prompt("a".repeat(length + 1)))
        }
    }

    @Test fun retainTimesDatesAndRepeatedNumbers() {
        assertTrue(sameEditNumbers("12.03.2027, godz. 15:30", "15:30 dnia 12.03.2027"))
        assertFalse(sameEditNumbers("15:30", "15:03"))
        assertFalse(sameEditNumbers("2 i 2", "2"))
        assertFalse(sameEditNumbers("-3,5%", "3,5%"))
        assertFalse(sameEditNumbers("piątek", "piątek o 12"))
    }
}
