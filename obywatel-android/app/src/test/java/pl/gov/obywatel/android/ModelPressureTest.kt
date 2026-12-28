// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelPressureTest {
    private val sample = PadSnapshot(8000000000L, 5000000000L, 500000000L,
        false, 8000000000L, 8000000000L, 0, null, null)

    @Test fun mappedWeightsHaveBoundedAllowanceAndNeverCountSwapAsRam() {
        val options = PadOptions(PadMode.SWAP, 16, true)
        val one = qwenPacks.single { it.parts.first().name == "Qwen3-1.7B-Q4_K_M.gguf" }
        val four = qwenPacks.single { it.parts.first().name == "Qwen3-4B-Q4_K_M.gguf" }
        val small = sample.copy(available = 2200000000L)
        val medium = sample.copy(available = 3400000000L)
        assertEquals(ModelAdmission.FULL, four.admission(sample, options))
        assertEquals(ModelAdmission.MAPPED_CPU, one.admission(small, options))
        assertEquals(ModelAdmission.MAPPED_CPU, four.admission(medium, options))
        assertEquals(ModelAdmission.BLOCKED, four.admission(small, options))
        assertEquals(ModelAdmission.BLOCKED, four.admission(medium.copy(free = 0), options))
        assertEquals(ModelAdmission.BLOCKED, four.admission(medium.copy(low = true), options))
        assertEquals(ModelAdmission.BLOCKED, four.admission(medium.copy(thermal = 3), options))
        assertEquals(ModelAdmission.BLOCKED, four.admission(medium.copy(total = 4000000000L), options))
        assertEquals(ModelAdmission.BLOCKED, four.admission(medium, options.copy(mmap = false)))
        assertEquals(ModelAdmission.BLOCKED, four.admission(medium, options.copy(mode = PadMode.NORMAL)))
        assertEquals(ModelAdmission.BLOCKED, four.admission(
            medium.copy(available = four.requiredRam + medium.threshold - 512000000L), options))
    }

    @Test fun normalProfileIncludesWeightsAndSystemReserve() {
        assertEquals(1024, modelContextCap(sample, PadMode.NORMAL, 4400000000L, false))
        assertEquals(2048, modelContextCap(sample, PadMode.NORMAL, 4000000000L, false))
        assertEquals(4096, modelContextCap(sample, PadMode.NORMAL, 3500000000L, false))
        assertEquals(8192, modelContextCap(sample, PadMode.NORMAL, 2500000000L, false))
        assertEquals(40960, modelContextCap(sample, PadMode.NORMAL, 1000000000L, false))
    }

    @Test fun recoveryAndPressureOverrideLargeContext() {
        for (mode in PadMode.entries) {
            assertEquals(1024, modelContextCap(sample, mode, 1L, true))
            assertEquals(1024, modelContextCap(sample.copy(low = true), mode, 1L, false))
            assertEquals(1024, modelContextCap(sample.copy(thermal = 3), mode, 1L, false))
        }
        assertEquals(2048, modelContextCap(sample.copy(free = 1L), PadMode.SWAP, 1L, false))
    }

    @Test fun swapFallbackAndLargeMappedModels() {
        assertEquals(3072L to 2048L, systemSwap("") { "Filename Type Size Used Priority\nzram0 partition 3 1 -1" })
        assertEquals(null to null, systemSwap("") { "" })
        val options = PadOptions(PadMode.SWAP, 16, true)
        val packs = qwenPacks.filter { it.repo.endsWith("/Qwen3-8B-GGUF") && it.parts.singleOrNull()?.size in listOf(4124161856L, 5027783488L) }
        assertEquals(2, packs.size)
        for (pack in packs) {
            val mem = sample.copy(available = pack.requiredRam + sample.threshold - 900000000L)
            assertEquals(ModelAdmission.MAPPED_CPU, pack.admission(mem, options))
            assertEquals(ModelAdmission.BLOCKED, pack.admission(mem.copy(free = null), options))
        }
    }
}
