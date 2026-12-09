// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplitOfficialAssetsTest {
    @Test fun splitAssetsMatchLegacyFixture() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val old = context.assets.open("content/official_document_content.json").bufferedReader().use {
            JSONObject(it.readText()).getJSONObject("documents")
        }
        val split = BundledOfficialContent.documents(context)
        // The aggregate is a frozen migration fixture. New split-only documents
        // are valid, but every historical entry must still be preserved.
        val legacyIds = old.keys().asSequence().toSet()
        val splitIds = split.keys().asSequence().toSet()
        assertTrue("Missing historical documents: ${legacyIds - splitIds}", splitIds.containsAll(legacyIds))
        val index = context.assets.open("content/documents/official/index.json").bufferedReader().use {
            JSONObject(it.readText()).getJSONArray("documents")
        }
        val indexedIds = (0 until index.length()).map { index.getString(it) }
        assertEquals(indexedIds.size, indexedIds.toSet().size)
        assertEquals(indexedIds.toSet(), splitIds)
        (splitIds - legacyIds).forEach { id ->
            val entry = split.getJSONObject(id)
            assertTrue("Empty title for $id", entry.getString("title").isNotBlank())
            assertTrue("Empty fields for $id", entry.getJSONArray("fields").length() > 0)
        }
        old.keys().forEach { id ->
            val expected = old.getJSONObject(id)
            // An intentional wording correction already present on main clarifies the
            // private/social nature of this template. Keep the migration fixture frozen
            // and require every other historical value to match exactly.
            if (id == "common_rights_nonparliamentary_mandate_act") {
                val defaults = expected.getJSONObject("defaults")
                assertEquals("PROJEKT — dokument  społeczny", defaults.getString("f0"))
                defaults.put("f0", "PROJEKT — dokument prywatny / społeczny")
            }
            assertTrue("Different content for $id", expected.toString() == split.getJSONObject(id).toString())
        }
    }

    @Test fun allGenericCatalogIdsHaveTheirOwnRuntimeSchema() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        JsonDocumentCatalog.synchronizeBuiltins(context)
        val expected = officialDocTypes.map { it.id } + privateSourceRecords.map { it.id } +
            churchBuiltinCatalogDefinitions().map { it.id } + familyBuiltinCatalogDefinitions().map { it.id }
        expected.distinct().forEach { id ->
            val json = requireNotNull(JsonDocumentCatalog.builtinEntry(context, id)) { "Missing $id" }
            assertEquals(id, BuiltinCatalogDefinition.parse(json).id)
        }
    }
}
