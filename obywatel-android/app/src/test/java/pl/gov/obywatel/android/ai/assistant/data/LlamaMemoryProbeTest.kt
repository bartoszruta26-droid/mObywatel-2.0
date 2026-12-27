// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.*
import org.junit.Test

class LlamaMemoryProbeTest {
    @Test fun convertsKiBToBytesAtExactLongBoundary() {
        val samples = mutableListOf<LlamaMemorySample>()
        val kib = Long.MAX_VALUE / 1024L
        LlamaMemoryProbe({ kib }, { samples.add(it) })
            .capture(LlamaMemoryPhase.AFTER_MODEL_LOAD, 128)
        assertEquals(listOf(LlamaMemorySample(
            LlamaMemoryPhase.AFTER_MODEL_LOAD, 128, kib * 1024L)), samples)
    }

    @Test fun omitsInvalidAndOverflowingReadings() {
        val samples = mutableListOf<LlamaMemorySample>()
        for (kib in listOf(-1L, 0L, Long.MAX_VALUE / 1024L + 1L, Long.MAX_VALUE)) {
            LlamaMemoryProbe({ kib }, { samples.add(it) })
                .capture(LlamaMemoryPhase.AFTER_PROMPT, 2048)
        }
        assertTrue(samples.isEmpty())
    }

    @Test fun invalidContextDoesNotInvokeSampler() {
        var calls = 0
        val probe = LlamaMemoryProbe({ calls++; 1L }, { fail("Unexpected sample") })
        for (tokens in listOf(Int.MIN_VALUE, 0, 127, 40961, Int.MAX_VALUE)) {
            probe.capture(LlamaMemoryPhase.BEFORE_NATIVE_ALLOCATION, tokens)
        }
        assertEquals(0, calls)
    }

    @Test fun subsequentSamplesSurviveOrdinaryReaderAndPublisherFailures() {
        var reads = 0
        val samples = mutableListOf<LlamaMemorySample>()
        val probe = LlamaMemoryProbe(
            { reads++; if (reads == 1) error("Unavailable") else reads.toLong() },
            { if (reads == 2) error("Unavailable publisher") else samples.add(it) }
        )
        probe.capture(LlamaMemoryPhase.BEFORE_NATIVE_ALLOCATION, 4096)
        probe.capture(LlamaMemoryPhase.AFTER_MODEL_LOAD, 4096)
        probe.capture(LlamaMemoryPhase.AFTER_PROMPT, 4096)
        assertEquals(listOf(LlamaMemorySample(
            LlamaMemoryPhase.AFTER_PROMPT, 4096, 3072L)), samples)
    }
}
