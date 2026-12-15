// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.math.BigInteger
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class LlamaContextBudgetReferenceTest {
    @Test fun deterministicCasesMatchArbitraryPrecisionReference() {
        val r = Random(20261214)
        repeat(20000) { i ->
            val requested = r.nextInt(128, 4097)
            val min = r.nextInt(128, requested + 1)
            val out = r.nextInt(1, requested)
            val input = r.nextInt(1, requested - out + 1)
            val cost = if (i % 5 == 0) Long.MAX_VALUE else r.nextLong(1, 1000001)
            val reserve = if (i % 7 == 0) Long.MAX_VALUE else r.nextLong(0, 1000000000)
            val fixed = if (i % 11 == 0) Long.MAX_VALUE else r.nextLong(0, 5000000000)
            val available = if (i % 3 == 0) Long.MAX_VALUE else r.nextLong(0, 16000000000)
            val budget = BigInteger.valueOf(available) - BigInteger.valueOf(reserve) -
                BigInteger.valueOf(fixed)
            val need = maxOf(min, out + input)
            val expected = if (budget < BigInteger.valueOf(cost) * BigInteger.valueOf(need.toLong())) {
                LlamaContextBudget.Decision.InsufficientMemory
            } else {
                LlamaContextBudget.Decision.Ready(
                    minOf(BigInteger.valueOf(requested.toLong()), budget / BigInteger.valueOf(cost)).toInt()
                )
            }
            assertEquals("case $i", expected,
                LlamaContextBudget.plan(requested, min, out, available, reserve, fixed, cost, input))
        }
    }
}
