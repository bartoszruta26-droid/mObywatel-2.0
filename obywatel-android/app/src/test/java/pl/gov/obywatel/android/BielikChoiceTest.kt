// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BielikChoiceTest {
    @Test fun allVariantsPinRevisionAndHaveIndependentKeys() {
        val catalog = ModelJson.parse(requireNotNull(javaClass.getResourceAsStream("/llm-models.json")).bufferedReader().use { it.readText() })
        assertEquals(11, catalog.bielik.size)
        val descriptors = org.json.JSONArray()
        catalog.bielik.forEach { item ->
            val rev = item.url.substringAfter("/resolve/").substringBefore('/').let { if (it == "main") "a".repeat(40) else it }
            val bytes = item.mb * 1000000L
            assertThrows(IllegalArgumentException::class.java) { item.descriptor(rev, bytes, "bad") }
            descriptors.put(item.descriptor(rev, bytes, item.hash))
        }
        val models = ModelJson.parse(org.json.JSONObject().put("version", 1).put("translateQwen", false)
            .put("models", descriptors).put("links", org.json.JSONArray()).toString()).models
        assertEquals(11, models.map { it.key }.distinct().size)
        assertTrue(models.all { it.isBielik && !it.isQwenFamily() })
    }
}
