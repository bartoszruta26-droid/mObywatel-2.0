// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class OfficialDocumentTemplateMetadataTest {
    private val documentId = CivicInterventionAgreementRenderer.DOCUMENT_ID
    private lateinit var targetContext: Context
    private lateinit var context: Context
    private lateinit var temporaryRoot: File
    private lateinit var bundled: JSONObject
    private val preferenceNames = mutableSetOf<String>()

    // Seed only the already-validated read cache: no network or updater mutation
    // is part of these resolution tests. Restore both fields after every case.
    private val loadedField = DownloadedOfficialCatalog::class.java.getDeclaredField("loaded").apply {
        isAccessible = true
    }
    private val snapshotField = DownloadedOfficialCatalog::class.java.getDeclaredField("snapshot").apply {
        isAccessible = true
    }
    private var savedLoaded = false
    private var savedSnapshot: Any? = null
    private var cacheReplaced = false

    @Before fun setUp() {
        targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        temporaryRoot = File(targetContext.cacheDir, "official-template-${UUID.randomUUID()}").apply {
            check(mkdirs())
        }
        context = object : ContextWrapper(targetContext) {
            override fun getFilesDir(): File = File(temporaryRoot, "files").apply { mkdirs() }
            override fun getNoBackupFilesDir(): File = File(temporaryRoot, "no-backup").apply { mkdirs() }
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val isolatedName = "${temporaryRoot.name}-$name"
                preferenceNames.add(isolatedName)
                return super.getSharedPreferences(isolatedName, mode)
            }
        }
        synchronized(DownloadedOfficialCatalog) {
            savedLoaded = loadedField.getBoolean(DownloadedOfficialCatalog)
            savedSnapshot = snapshotField.get(DownloadedOfficialCatalog)
            loadedField.setBoolean(DownloadedOfficialCatalog, true)
            snapshotField.set(DownloadedOfficialCatalog, null)
            cacheReplaced = true
        }
        bundled = JSONObject(BundledOfficialContent.documents(context).getJSONObject(documentId).toString())
        assertEquals(27, bundledFields().size)
    }

    @After fun tearDown() {
        if (cacheReplaced) synchronized(DownloadedOfficialCatalog) {
            loadedField.setBoolean(DownloadedOfficialCatalog, savedLoaded)
            snapshotField.set(DownloadedOfficialCatalog, savedSnapshot)
        }
        if (::targetContext.isInitialized) preferenceNames.forEach { targetContext.deleteSharedPreferences(it) }
        if (::temporaryRoot.isInitialized) temporaryRoot.deleteRecursively()
    }

    private fun bundledFields(): List<String> = bundled.getJSONArray("fields").let { fields ->
        (0 until fields.length()).map { fields.getString(it) }
    }

    private fun definition(fields: List<String> = bundledFields()): JSONObject =
        BuiltinCatalogDefinition.positional(documentId, bundled.getString("title"), "", "official",
            fields, bundled.getString("note")).json("Służba społeczna")
            .put("templateMarkdown", bundled.getString("templateMarkdown"))

    private fun materializedFile() = File(context.filesDir, "document-catalog-v1/documents/builtin/$documentId.json")

    private fun writeDefinition(entry: JSONObject) {
        val file = materializedFile()
        check(file.parentFile!!.mkdirs() || file.parentFile!!.isDirectory)
        file.writeText(entry.toString(), Charsets.UTF_8)
    }

    private fun template(): String? = OfficialDocumentContentRepository.templateMarkdown(context, documentId)

    private fun note(): String = OfficialDocumentContentRepository.note(context, documentId, "Nota awaryjna")

    @Test fun missingMaterializationReadsBundledTemplateAndNotice() {
        assertFalse(materializedFile().exists())
        assertEquals(bundledFields(), OfficialDocumentContentRepository.fields(context, documentId, emptyList()))
        assertEquals(bundled.getString("templateMarkdown"), template())
        assertEquals(bundled.getString("note"), note())
    }

    @Test fun synchronizationPreservesCompleteTemplateAndSuggestions() {
        JsonDocumentCatalog.synchronizeBuiltins(context)
        val entry = requireNotNull(JsonDocumentCatalog.builtinEntry(context, documentId))
        assertEquals(bundled.getString("templateMarkdown"), entry.getString("templateMarkdown"))
        assertEquals(bundledFields(), BuiltinCatalogDefinition.parse(entry).fields.map { it.label })
        val suggestions = bundled.getJSONObject("suggestions")
        suggestions.keys().forEach { key ->
            val expected = suggestions.getJSONArray(key)
            val actual = entry.getJSONObject("suggestions").getJSONArray(key)
            assertEquals(expected.length(), actual.length())
            for (index in 0 until expected.length()) assertEquals(expected.getString(index), actual.getString(index))
        }
        assertEquals(bundled.getString("templateMarkdown"), template())
    }

    @Test fun staleMaterializationMayInheritTemplateOnlyForUnchangedFields() {
        val entry = definition().apply { remove("templateMarkdown") }
        entry.put("note", "Nota wybranej zmaterializowanej definicji")
        writeDefinition(entry)
        assertEquals(bundled.getString("templateMarkdown"), template())
        assertEquals("Nota wybranej zmaterializowanej definicji", note())
    }

    @Test fun absentMetadataNeverFallsBackAcrossChangedFieldIdentityOrOrder() {
        val fields = bundledFields()
        val reordered = fields.toMutableList().apply { this[0] = fields[1]; this[1] = fields[0] }
        val renamed = fields.toMutableList().apply { this[0] = "Inna tożsamość pola" }
        for (differentFields in listOf(reordered, renamed, fields.dropLast(1))) {
            writeDefinition(definition(differentFields).apply { remove("templateMarkdown"); remove("note") })
            assertEquals(differentFields, OfficialDocumentContentRepository.fields(context, documentId, fields))
            assertNull("Wzór nie może używać innego przypisania pól niż UI", template())
            assertEquals("", note())
        }
    }

    @Test fun selectedTemplateAndNoticeTakePrecedenceOverBundledMetadata() {
        val selectedTemplate = bundled.getString("templateMarkdown") + "\nDodatkowa treść wybranego źródła."
        writeDefinition(definition().put("templateMarkdown", selectedTemplate).put("note", "Nota wybranego źródła"))
        assertEquals(selectedTemplate, template())
        assertEquals("Nota wybranego źródła", note())
    }

    @Test fun invalidOrExplicitlyEmptyTemplateDoesNotTriggerBundledFallback() {
        for (invalid in listOf<Any>("", " \n", JSONObject.NULL, JSONObject(), JSONArray(), 123)) {
            writeDefinition(definition().put("templateMarkdown", invalid))
            assertNull("Nieprawidłowy obecny wzór nie może być zastąpiony innym", template())
        }
    }

    @Test fun templateIsRejectedWhenUiWouldNeedFallbackFields() {
        val missingFields = definition().apply { remove("fields") }
        val emptyFields = definition().put("fields", JSONArray())
        val malformedFields = definition().put("fields", JSONArray(bundledFields()).put(0, 123))
        for (entry in listOf(missingFields, emptyFields, malformedFields)) {
            writeDefinition(entry)
            assertNull("Wzór wymaga jawnych poprawnych pól wybranego źródła", template())
        }
    }

    @Test fun invalidOrExplicitlyEmptyNoticeReturnsEmptyWithoutThrowing() {
        for (invalid in listOf<Any>("", " \n", JSONObject.NULL, JSONObject(), JSONArray(), 123)) {
            writeDefinition(definition().put("note", invalid))
            assertTrue("Wadliwa nota nie może być ukryta przez fallback", note().isBlank())
        }
    }

    @Test fun compatibleDownloadedDefinitionInheritsBundledMetadataNotLowerPriorityLocalMetadata() {
        writeDefinition(definition().put("templateMarkdown", "Wzór niższego źródła")
            .put("note", "Nota niższego źródła"))
        val downloaded = JSONObject()
            .put("title", bundled.getString("title"))
            .put("fields", JSONArray(bundledFields()))
            .put("defaults", JSONObject().put("f0", "Wartość z pobranego katalogu"))
            .put("suggestions", JSONObject().put("f0", JSONArray().put("Podpowiedź z pobranego katalogu")))
        DocumentCatalogUpdatePolicy.compatible(downloaded, bundled)
        assertFalse(downloaded.has("note"))
        assertFalse(downloaded.has("templateMarkdown"))
        synchronized(DownloadedOfficialCatalog) {
            snapshotField.set(DownloadedOfficialCatalog, JSONObject().put("documents", JSONObject().put(documentId, downloaded)))
        }
        assertEquals("Wartość z pobranego katalogu", OfficialDocumentContentRepository.defaults(context, documentId)["f0"])
        assertEquals(bundledFields(), OfficialDocumentContentRepository.fields(context, documentId, emptyList()))
        assertEquals(bundled.getString("templateMarkdown"), template())
        assertEquals(bundled.getString("note"), note())
    }
}
