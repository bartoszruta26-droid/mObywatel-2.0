// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class TabletModelDiscoveryTest {
    @Test fun profilesSeparateLightModelsAndExternalGenerators() {
        assertEquals(22, tabletModelDiscovery.size)
        assertEquals(22, tabletModelDiscovery.map { it.id }.toSet().size)
        assertEquals(TabletProfile.CPU_8, TabletProfile.fromStored(null))
        val small = tabletModelDiscovery.filter { it.fitsProfile(TabletProfile.CPU_8) }
        val larger = tabletModelDiscovery.filter { it.fitsProfile(TabletProfile.NPU_16) }
        assertTrue(larger.containsAll(small))
        assertTrue(larger.size > small.size)
        assertTrue(small.any { it.repo.contains("Qwen3-VL-2B") })
        assertTrue(larger.any { it.repo.contains("Qwen3-VL-8B") })
        assertTrue(small.any { it.repo.contains("SmolLM2") })
        assertTrue(tabletModelDiscovery.filter { it.repo.startsWith("Qwen/Qwen-Image") }.all {
            it.task == DiscoveryTask.IMAGE && !it.fitsProfile(TabletProfile.NPU_16)
        })
        assertTrue(tabletModelDiscovery.all { it.files.startsWith("https://huggingface.co/") })
    }
}
