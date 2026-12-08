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
        assertEquals(old.keys().asSequence().toSet(), split.keys().asSequence().toSet())
        old.keys().forEach { id ->
            assertTrue("Different content for $id", old.getJSONObject(id).toString() == split.getJSONObject(id).toString())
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
