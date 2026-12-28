// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PagedGgufTest {
    private val weights = QwenPart("model.gguf", 4_800_000_000L, "")
    private val pack = QwenPack("test", "repo", "rev", listOf(weights))
    private val total = 7_500_000_000L

    @Test fun keepsReserveAndDefaultBudget() {
        assertEquals(pack.requiredRam, pack.ramBudget(false))
        assertEquals(pack.reserveBytes + 1_600_000_000L, pack.ramBudget(true))
        val small = pack.copy(parts = listOf(weights.copy(size = 500_000_000L)))
        assertEquals(small.requiredRam, small.ramBudget(true))
    }

    @Test fun onlySingleGgufOn64BitWithEnoughPhysicalMemory() {
        assertTrue(pack.canPage(total, true))
        assertFalse(pack.canPage(total, false))
        assertFalse(pack.canPage(pack.requiredRam - 1, true))
        assertFalse(pack.copy(parts = listOf(weights, weights)).canPage(total * 2, true))
        assertFalse(pack.copy(parts = listOf(weights.copy(name = "model.onnx"))).canPage(total, true))
    }
}
