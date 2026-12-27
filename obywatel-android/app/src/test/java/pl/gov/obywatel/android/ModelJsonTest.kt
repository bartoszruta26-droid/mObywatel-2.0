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
        assertEquals(41, catalog.models.size)
        assertEquals(20, catalog.links.size)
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
