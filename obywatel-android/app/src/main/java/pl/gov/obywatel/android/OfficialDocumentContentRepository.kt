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
/** The split bundled assets are the canonical content source. The frozen
 * migration snapshot lives in androidTest/assets; the legacy aggregate in main
 * assets is archival and is not read by this runtime. */
internal object BundledOfficialContent {
    private const val DIR = "content/documents/official"
    @Volatile private var cached: JSONObject? = null

    @Synchronized fun documents(context: Context): JSONObject {
        cached?.let { return it }
        val index = context.assets.open("$DIR/index.json").bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        require(index.getInt("schemaVersion") == 5)
        val ids = index.getJSONArray("documents")
        val documents = JSONObject()
        for (i in 0 until ids.length()) {
            val id = ids.getString(i)
            require(id.matches(Regex("[a-zA-Z0-9_-]{1,120}")) && !documents.has(id))
            val entry = context.assets.open("$DIR/$id.json").bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
            documents.put(id, entry)
        }
        cached = documents
        return documents
    }

    @Synchronized fun invalidate() { cached = null }
}

internal object OfficialDocumentContentRepository {
    @Volatile private var legalTextsCached: JSONObject? = null

    private fun documentEntry(context: Context, documentId: String): JSONObject? =
        DownloadedOfficialCatalog.entry(context, documentId) ?: JsonDocumentCatalog.builtinEntry(context, documentId)?.takeIf {
            it.optString("kind", "official") == "official"
        } ?: BundledOfficialContent.documents(context).optJSONObject(documentId)

    fun title(context: Context, documentId: String, fallback: String): String = runCatching {
        documentEntry(context, documentId)?.optString("title")?.takeIf { it.isNotBlank() } ?: fallback
    }.getOrDefault(fallback)

    fun fields(context: Context, documentId: String, fallback: List<String>): List<String> = runCatching {
        val array = documentEntry(context, documentId)?.optJSONArray("fields")
            ?: return fallback
        (0 until array.length()).map { array.getString(it) }.ifEmpty { fallback }
    }.getOrDefault(fallback)

    /** Read template text from the same definition used by fields().
     * Older materialized/downloaded entries may omit the key. A bundled fallback
     * is safe only while their positional field labels and order still match.
     * An explicitly blank or invalid template must not be hidden by that fallback. */
    fun templateMarkdown(context: Context, documentId: String): String? = runCatching {
        val entry = documentEntry(context, documentId) ?: return@runCatching null
        if (definitionFields(entry) == null) return@runCatching null
        val source = if (entry.has("templateMarkdown")) entry
            else matchingBundledEntry(context, documentId, entry) ?: return@runCatching null
        (source.opt("templateMarkdown") as? String)?.takeIf { it.isNotBlank() }
    }.getOrNull()

    /** Keep the notice aligned with the selected definition. The catalog updater
     * intentionally omits notices; inherit the bundled notice only for identical
     * fields. A malformed or explicitly empty notice stays empty for fail-closed UI. */
    fun note(context: Context, documentId: String, fallback: String): String = runCatching {
        val entry = documentEntry(context, documentId) ?: return@runCatching fallback
        if (entry.has("note")) return@runCatching entry.opt("note") as? String ?: ""
        val bundled = matchingBundledEntry(context, documentId, entry) ?: return@runCatching ""
        if (bundled.has("note")) bundled.opt("note") as? String ?: "" else fallback
    }.getOrDefault("")

    private fun definitionFields(entry: JSONObject): List<String>? {
        val array = entry.optJSONArray("fields") ?: return null
        if (array.length() == 0) return null
        val fields = ArrayList<String>(array.length())
        for (index in 0 until array.length()) {
            fields.add(array.opt(index) as? String ?: return null)
        }
        return fields
    }

    private fun matchingBundledEntry(context: Context, documentId: String, entry: JSONObject): JSONObject? {
        val fields = definitionFields(entry) ?: return null
        val bundled = BundledOfficialContent.documents(context).optJSONObject(documentId) ?: return null
        return bundled.takeIf { definitionFields(it) == fields }
    }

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
        // Schema version alone cannot detect revised legal text in a new APK.
        // This cache contains only bundled reference material, never user records.
        val bundled = context.assets.open("content/legal_reference_texts.json").use { it.readBytes() }
        val stale = !file.exists() || runCatching {
            !file.readBytes().contentEquals(bundled)
        }.getOrDefault(true)
        if (stale) {
            val temp = File(file.parentFile, "legal_reference_texts.json.tmp")
            temp.writeBytes(bundled)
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
        BundledOfficialContent.invalidate()
        val legalFile = File(File(context.filesDir, "official-content").apply { mkdirs() }, "legal_reference_texts.json")
        val legalTemp = File(legalFile.parentFile, "legal_reference_texts.json.tmp")
        context.assets.open("content/legal_reference_texts.json").use { input ->
            legalTemp.outputStream().use { output -> input.copyTo(output) }
        }
        if (!legalTemp.renameTo(legalFile)) {
            legalTemp.copyTo(legalFile, overwrite = true)
            legalTemp.delete()
        }
        legalTextsCached = null
        // Recreate split runtime definitions from current shipped assets.
        JsonDocumentCatalog.synchronizeBuiltins(context)
    }
}

