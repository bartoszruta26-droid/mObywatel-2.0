// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class JsonDocumentTemplateCodecTest {
    private val sample = """{"schemaVersion":1,"id":"custom_note","group":"Moje dokumenty","title":"Notatka","fields":["Temat","Treść"],"defaults":{"f0":"Temat roboczy"},"note":""}"""
    private fun parse(s: String) = JsonDocumentTemplateCodec.parseCustom(s.toByteArray(Charsets.UTF_8))
    @Test fun roundTripRetainsFieldOrderDefaultsAndGroup() {
        val template = parse(sample)
        assertEquals("custom_note", template.id)
        assertEquals(listOf("Temat", "Treść"), template.fields)
        assertEquals(mapOf("f0" to "Temat roboczy"), template.defaults)
        assertEquals(template, parse(template.toJson().toString()))
        assertTrue(template.asSourceRecord().note.contains("nie jest dokumentem wystawionym"))
    }
    @Test fun rejectsBuiltInOverwritePathTraversalAndUnknownKeys() {
        listOf("identity", "custom_../escape", "../custom_note", "custom_").forEach { id ->
            assertTrue(runCatching { parse(sample.replace("custom_note", id)) }.isFailure)
        }
        assertTrue(runCatching { parse(sample.replace("\"note\":\"\"", "\"note\":\"\",\"execute\":true")) }.isFailure)
    }
    @Test fun rejectsDuplicateKeysWrongTypesAndOutOfRangeDefaults() {
        assertTrue(runCatching { parse(sample.replace("\"schemaVersion\":1", "\"schemaVersion\":1,\"schemaVersion\":1")) }.isFailure)
        assertTrue(runCatching { parse(sample.replace("\"schemaVersion\":1", "\"schemaVersion\":\"1\"")) }.isFailure)
        assertTrue(runCatching { parse(sample.replace("\"f0\"", "\"f2\"")) }.isFailure)
        assertTrue(runCatching { parse(sample.replace("\"Temat roboczy\"", "123")) }.isFailure)
    }
}
