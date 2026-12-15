// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.math.BigInteger
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** Arithmetic oracle, not device memory or native inference evidence. */
class LlamaContextBudgetOracleTest {
    @Test fun agreesWithIndependentBigIntegerOracle() {
        val random = Random(20261214)
        val samples = listOf(0L, 1L, 127L, 128L, 1000L,
            Long.MAX_VALUE / 2, Long.MAX_VALUE - 1, Long.MAX_VALUE)
        repeat(20_000) { index ->
            val requested = random.nextInt(128, 4097)
            val minimum = random.nextInt(128, requested + 1)
            val output = random.nextInt(1, requested)
            val input = random.nextInt(1, requested - output + 1)
            val available = if (index % 2 == 0) samples.random(random)
                else random.nextLong(0L, Long.MAX_VALUE)
            val reserve = if (index % 3 == 0) samples.random(random)
                else random.nextLong(0L, Long.MAX_VALUE)
            val fixed = if (index % 5 == 0) samples.random(random)
                else random.nextLong(0L, Long.MAX_VALUE)
            val perToken = if (index % 7 == 0) Long.MAX_VALUE
                else random.nextLong(1L, 100000L)
            val required = maxOf(minimum, output + input)
            val remaining = BigInteger.valueOf(available)
                .subtract(BigInteger.valueOf(reserve)).subtract(BigInteger.valueOf(fixed))
            val affordable = if (remaining.signum() < 0) BigInteger.valueOf(-1)
                else remaining.divide(BigInteger.valueOf(perToken))
            val expected = if (affordable < BigInteger.valueOf(required.toLong()))
                LlamaContextBudget.Decision.InsufficientMemory
            else LlamaContextBudget.Decision.Ready(
                affordable.min(BigInteger.valueOf(requested.toLong())).toInt())
            val actual = LlamaContextBudget.plan(requested, minimum, output, available,
                reserve, fixed, perToken, input)
            assertEquals("Arithmetic case $index", expected, actual)
        }
    }
}
