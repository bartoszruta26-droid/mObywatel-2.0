// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ModelJsonTest {
    private fun original() = requireNotNull(javaClass.getResourceAsStream("/llm-models.json"))
        .bufferedReader().use { JSONObject(it.readText()) }

    @Test fun bundledListsPreserveOrderAndDefaults() {
        val catalog = ModelJson.parse(original().toString())
        assertEquals(55, catalog.models.size)
        assertEquals(22, catalog.links.size)
        assertFalse(catalog.translateQwen)
        assertEquals(BIELIK_REPO, catalog.models.first().repo)
        assertFalse(catalog.models.first().isQwenFamily())
        assertTrue(catalog.models.filter { it.onnx }.all { it.isQwenFamily() })
        assertTrue(catalog.links.any { it.id == QwenMcpAgentProfile.DEFAULT_MODEL_ID })
    }

    @Test fun replacementControlsRankingAndMemory() {
        val root = original().put("translateQwen", true)
        val rows = root.getJSONArray("models")
        rows.put(rows.remove(0))
        rows.getJSONObject(0).put("reserveMb", 1500)
        val parsed = ModelJson.parse(root.toString())
        assertTrue(parsed.translateQwen)
        assertEquals(BIELIK_REPO, parsed.models.last().repo)
        assertEquals(1500000000L, parsed.models.first().reserveBytes)
    }

    @Test fun padNeverAddsSwapToRam() {
        val catalog = ModelJson.parse(original().toString())
        val four = catalog.models.single { it.parts.first().name == "Qwen3-4B-Q4_K_M.gguf" }
        val eight = catalog.models.single { it.parts.first().name == "Qwen3-8B-Q4_K_M.gguf" }
        val s = PadSnapshot(8000000000L, 5000000000L, 500000000L, false,
            8000000000L, 7000000000L, 0, null, null)
        assertTrue(four.fitsAvailable(s.available, s.threshold))
        assertFalse(eight.fitsAvailable(s.available, s.threshold))
        assertEquals(4096, s.cap(PadMode.SWAP, four.requiredRam))
        assertEquals(2048, s.copy(free = 1).cap(PadMode.SWAP, four.requiredRam))
        assertEquals(1024, s.copy(thermal = 3).cap(PadMode.PAD, four.requiredRam))
        assertEquals(1024, s.copy(low = true).cap(PadMode.LARGE, four.requiredRam))
        assertEquals(4096L, procKiB("SwapFree:  4 kB", "SwapFree"))
        assertNull(procKiB("SwapFree: -1 kB", "SwapFree"))
        assertNull(procKiB("", "SwapFree"))
    }

    @Test fun distillFamiliesHaveUniqueInstallations() {
        val packs = ModelJson.parse(original().toString()).models
        val distill = packs.filter { it.isDistill38 }
        assertEquals(16, distill.size)
        assertEquals(16, distill.distinctBy { it.key }.size)
        for (size in listOf("2B", "4B")) {
            val variants = distill.filter { it.title.contains(" $size ") }
            assertEquals(4, variants.size)
            assertTrue(variants.all { it.parts.single().size > 1000000000L && it.isQwenFamily() })
        }
    }

    @Test fun invalidPackagesAreRejected() {
        for ((key, value) in listOf("name" to "../x.gguf", "url" to "https://example.org/a", "sha256" to "0")) {
            val root = original()
            root.getJSONArray("models").getJSONObject(0).getJSONArray("parts").getJSONObject(0).put(key, value)
            assertThrows(IllegalArgumentException::class.java) { ModelJson.parse(root.toString()) }
        }
        val root = original()
        val rows = root.getJSONArray("models")
        rows.put(rows.getJSONObject(0))
        assertThrows(IllegalArgumentException::class.java) { ModelJson.parse(root.toString()) }
    }
}
