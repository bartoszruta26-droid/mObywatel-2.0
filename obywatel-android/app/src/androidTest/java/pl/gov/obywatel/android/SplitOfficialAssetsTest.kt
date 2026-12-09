// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class SplitOfficialAssetsTest {
    private fun frozenMigrationDocuments(): JSONObject {
        // This snapshot belongs to the test APK, not the application assets.
        // Its exact bytes come from the last verified migration baseline.
        val bytes = InstrumentationRegistry.getInstrumentation().context.assets
            .open("migration/official_document_content-schema5.json").use { it.readBytes() }
        val checksum = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        assertEquals("Frozen migration snapshot was modified",
            "3a2e81ad523212fe008ec8a15c3e4de70482835dd82e9ccc906a1e049fe8a17f", checksum)
        val fixture = JSONObject(bytes.toString(Charsets.UTF_8))
        assertEquals(5, fixture.getInt("schemaVersion"))
        return fixture.getJSONObject("documents").also { assertEquals(255, it.length()) }
    }

    private fun assertJsonContentEquals(path: String, expected: Any?, actual: Any?) {
        when (expected) {
            is JSONObject -> {
                assertTrue("Expected object at $path", actual is JSONObject)
                val value = actual as JSONObject
                val keys = expected.keys().asSequence().toSet()
                assertEquals("Different keys at $path", keys, value.keys().asSequence().toSet())
                keys.sorted().forEach { key ->
                    assertJsonContentEquals("$path.$key", expected.get(key), value.get(key))
                }
            }
            is JSONArray -> {
                assertTrue("Expected array at $path", actual is JSONArray)
                val value = actual as JSONArray
                assertEquals("Different array size at $path", expected.length(), value.length())
                for (i in 0 until expected.length()) {
                    assertJsonContentEquals("$path[$i]", expected.get(i), value.get(i))
                }
            }
            else -> assertEquals("Different content at $path", expected, actual)
        }
    }

    @Test fun splitAssetsMatchLegacyFixture() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val old = frozenMigrationDocuments()
        val split = BundledOfficialContent.documents(context)
        // New split-only documents are valid; every historical value is checked.
        // JSON object ordering is irrelevant, but array order and leaf values are not.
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
        legacyIds.sorted().forEach { id ->
            assertJsonContentEquals(id, old.getJSONObject(id), split.getJSONObject(id))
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
