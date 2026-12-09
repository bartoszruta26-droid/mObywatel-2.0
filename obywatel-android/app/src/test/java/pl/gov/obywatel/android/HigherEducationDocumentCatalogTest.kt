// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class HigherEducationDocumentCatalogTest {
    private val dir = listOf(File("src/main/assets/content/documents/official"), File("obywatel-android/app/src/main/assets/content/documents/official")).first { it.isDirectory }
    @Test fun everyJsonTemplateHasMatchingRouteGroupAndFields() {
        val index = JSONObject(File(dir, "index.json").readText()).getJSONArray("documents")
        val ids = (0 until index.length()).map { index.getString(it) }.filter { it.startsWith("higher_ed_") }
        assertEquals(69, ids.size)
        assertEquals(ids.toSet(), higherEducationDocumentTypes.map { it.id }.toSet())
        ids.forEach { id ->
            val json = JSONObject(File(dir, "$id.json").readText())
            val fields = json.getJSONArray("fields")
            val type = officialDocTypes.single { it.id == id }
            assertEquals(type.title, json.getString("title"))
            assertEquals(type.fields, (0 until fields.length()).map { fields.getString(it) })
            assertEquals(type.note, json.getString("note"))
            assertEquals(HIGHER_EDUCATION_GROUP, json.getString("group"))
            assertEquals(HIGHER_EDUCATION_GROUP, documentVisibilityGroup(id))
            assertTrue(documentDisplayOptions.any { it.first == id })
            assertTrue(officialGraphicDocumentFields(id).isNotEmpty())
            assertEquals(DocumentRouteType.DOCUMENT, DocumentRouteRegistry.find(id)?.type)
            assertEquals("hidden", defaultDocumentPlacements[id])
            assertTrue(json.getJSONObject("defaults").getString("f0").contains("PROJEKT / REJESTR WEWNĘTRZNY"))
        }
    }
}
