// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LlamaContextBudgetTest {
    private val insufficient = LlamaContextBudget.Decision.InsufficientMemory
    private fun ready(tokens: Int) = LlamaContextBudget.Decision.Ready(tokens)
    private fun plan(
        available: Long, reserve: Long = 100, fixed: Long = 100,
        perToken: Long = 1, requested: Int = 4096,
        minimum: Int = 128, output: Int = 64
    ) = LlamaContextBudget.plan(requested, minimum, output, available, reserve, fixed, perToken)

    @Test fun preservesRequestedContextOrReducesToAffordableSize() {
        assertEquals(ready(4096), plan(4296))
        assertEquals(ready(1024), plan(1224))
        assertEquals(ready(128), plan(328))
        assertEquals(insufficient, plan(327))
    }

    @Test fun refusesWhenReserveOrWorkingSetCannotBeCovered() {
        assertEquals(insufficient, plan(200))
        assertEquals(insufficient, plan(99))
        assertEquals(insufficient, plan(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE))
    }

    @Test fun handlesLargeEstimatesWithoutArithmeticOverflow() {
        assertEquals(insufficient, plan(Long.MAX_VALUE, 0, 0, Long.MAX_VALUE))
        assertEquals(ready(4096), plan(Long.MAX_VALUE, 0, 0))
    }

    @Test fun reservesAtLeastOneInputTokenInAdditionToOutput() {
        assertEquals(insufficient, plan(400, output = 200))
        assertEquals(ready(201), plan(401, output = 200))
    }

    @Test fun rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException::class.java) { plan(1000, perToken = 0) }
        assertThrows(IllegalArgumentException::class.java) { plan(-1) }
        assertThrows(IllegalArgumentException::class.java) { plan(1000, requested = 4097) }
        assertThrows(IllegalArgumentException::class.java) { plan(1000, requested = 128, output = 128) }
    }
}
