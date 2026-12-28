// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class GgufPresetTest {
    @Test fun automaticAndManualPresets() {
        assertEquals(GgufPreset.SMALL, GgufPreset.choose(null, "Qwen3-1.7B.gguf", 1_100_000_000L))
        assertEquals(GgufPreset.MEDIUM, GgufPreset.choose("AUTO", "Qwen3-4B.gguf", 1_700_000_000L))
        assertEquals(GgufPreset.LARGE, GgufPreset.choose("AUTO", "qwen3-8b-q3.gguf", 3_900_000_000L))
        assertEquals(GgufPreset.LARGE, GgufPreset.choose("unknown", "model.gguf", 4_000_000_000L))
        assertEquals(GgufPreset.MEDIUM, GgufPreset.choose("MEDIUM", "model.gguf", 4_000_000_000L))
        assertEquals(listOf(4096, 2048, 1024), GgufPreset.values().map { it.tokens })
        assertEquals(listOf(256, 128, 64), GgufPreset.values().map { it.batch })
        assertEquals(listOf(8, 8, 4), GgufPreset.values().map { it.bits })
    }

    @Test fun swapCountersAreOptionalAndConsistent() {
        assertEquals(SwapStats(8388608, 2048), SwapStats.parse(sequenceOf(
            "MemTotal: 7100000 kB", "SwapFree:   2048 kB", "SwapTotal: 8388608 kB")))
        assertEquals(SwapStats(0, 0), SwapStats.parse(sequenceOf("SwapTotal: 0 kB", "SwapFree: 0 kB")))
        assertNull(SwapStats.parse(emptySequence()))
        assertNull(SwapStats.parse(sequenceOf("SwapFree: 9 kB", "SwapTotal: 8 kB")))
        assertNull(SwapStats.parse(sequenceOf("SwapFree: 0 kB", "SwapTotal: unknown")))
    }
}
