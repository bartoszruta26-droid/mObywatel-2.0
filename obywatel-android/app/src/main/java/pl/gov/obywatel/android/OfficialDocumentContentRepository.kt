// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Unencrypted, app-private repository of static document templates.
 * Source JSON is bundled as an asset and copied atomically to filesDir on first use.
 * User-entered values are never stored here; they remain in OfficialDocumentStore.
 */
internal object OfficialDocumentContentRepository {
    private const val ASSET_PATH = "content/official_document_content.json"
    private const val FILE_NAME = "official_document_content.json"
    private const val SCHEMA_VERSION = 5
    @Volatile private var cached: JSONObject? = null
    @Volatile private var legalTextsCached: JSONObject? = null

    private fun contentFile(context: Context): File =
        File(File(context.filesDir, "official-content").apply { mkdirs() }, FILE_NAME)

    @Synchronized
    private fun readRoot(context: Context): JSONObject {
        cached?.let { return it }
        val target = contentFile(context)
        val needsInstall = !target.exists() || runCatching {
            JSONObject(target.readText(Charsets.UTF_8)).optInt("schemaVersion") != SCHEMA_VERSION
        }.getOrDefault(true)
        if (needsInstall) {
            val temp = File(target.parentFile, "$FILE_NAME.tmp")
            context.assets.open(ASSET_PATH).use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
        val root = JSONObject(target.readText(Charsets.UTF_8))
        require(root.optInt("schemaVersion") == SCHEMA_VERSION) { "Nieobsługiwana wersja katalogu treści dokumentów." }
        cached = root
        return root
    }

    private fun documentEntry(context: Context, documentId: String): JSONObject? =
        JsonDocumentCatalog.builtinEntry(context, documentId)
            ?: readRoot(context).getJSONObject("documents").optJSONObject(documentId)

    fun title(context: Context, documentId: String, fallback: String): String = runCatching {
        documentEntry(context, documentId)?.optString("title")?.takeIf { it.isNotBlank() } ?: fallback
    }.getOrDefault(fallback)

    fun fields(context: Context, documentId: String, fallback: List<String>): List<String> = runCatching {
        val array = documentEntry(context, documentId)?.optJSONArray("fields")
            ?: return fallback
        (0 until array.length()).map { array.getString(it) }.ifEmpty { fallback }
    }.getOrDefault(fallback)

    fun defaults(context: Context, documentId: String): Map<String, String> = runCatching {
        val fields = documentEntry(context, documentId)?.optJSONObject("defaults") ?: return emptyMap()
        buildMap {
            val keys = fields.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = fields.getString(key)
                if (value.isNotEmpty()) put(key, value)
            }
        }
    }.getOrDefault(emptyMap())

    fun suggestions(context: Context, documentId: String, fieldKey: String): List<String> = runCatching {
        val values = documentEntry(context, documentId)?.optJSONObject("suggestions")?.optJSONArray(fieldKey)
            ?: return emptyList()
        (0 until values.length()).map { values.getString(it) }
    }.getOrDefault(emptyList())

    @Synchronized
    private fun readLegalTexts(context: Context): JSONObject {
        legalTextsCached?.let { return it }
        val file = File(File(context.filesDir, "official-content").apply { mkdirs() }, "legal_reference_texts.json")
        val stale = !file.exists() || runCatching {
            JSONObject(file.readText(Charsets.UTF_8)).optInt("schemaVersion") != 4
        }.getOrDefault(true)
        if (stale) {
            val temp = File(file.parentFile, "legal_reference_texts.json.tmp")
            context.assets.open("content/legal_reference_texts.json").use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            if (!temp.renameTo(file)) { temp.copyTo(file, overwrite = true); temp.delete() }
        }
        return JSONObject(file.readText(Charsets.UTF_8)).also { legalTextsCached = it }
    }

    fun legalText(context: Context, key: String, fallback: String = ""): String = runCatching {
        readLegalTexts(context).getJSONObject("texts").optString(key).takeIf { it.isNotBlank() } ?: fallback
    }.getOrDefault(fallback)

    /** Explicit refresh for future content updates; does not touch user records. */
    @Synchronized
    fun refresh(context: Context) {
        val target = contentFile(context)
        val temp = File(target.parentFile, "$FILE_NAME.tmp")
        context.assets.open(ASSET_PATH).use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        val legalFile = File(target.parentFile, "legal_reference_texts.json")
        val legalTemp = File(target.parentFile, "legal_reference_texts.json.tmp")
        context.assets.open("content/legal_reference_texts.json").use { input ->
            legalTemp.outputStream().use { output -> input.copyTo(output) }
        }
        if (!legalTemp.renameTo(legalFile)) {
            legalTemp.copyTo(legalFile, overwrite = true)
            legalTemp.delete()
        }
        cached = null
        legalTextsCached = null
    }
}
