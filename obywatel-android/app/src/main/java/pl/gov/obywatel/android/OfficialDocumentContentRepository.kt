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
    private const val SCHEMA_VERSION = 1
    @Volatile private var cached: JSONObject? = null

    private fun contentFile(context: Context): File =
        File(File(context.filesDir, "official-content").apply { mkdirs() }, FILE_NAME)

    @Synchronized
    private fun readRoot(context: Context): JSONObject {
        cached?.let { return it }
        val target = contentFile(context)
        if (!target.exists()) {
            val temp = File(target.parentFile, "$FILE_NAME.tmp")
            context.assets.open(ASSET_PATH).use { input -> temp.outputStream().use(input::copyTo) }
            check(temp.renameTo(target)) { "Nie można zainstalować katalogu treści dokumentów." }
        }
        val root = JSONObject(target.readText(Charsets.UTF_8))
        require(root.optInt("schemaVersion") == SCHEMA_VERSION) { "Nieobsługiwana wersja katalogu treści dokumentów." }
        cached = root
        return root
    }

    fun defaults(context: Context, documentId: String): Map<String, String> = runCatching {
        val fields = readRoot(context).getJSONObject("documents")
            .optJSONObject(documentId)?.optJSONObject("defaults") ?: return emptyMap()
        buildMap {
            val keys = fields.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                put(key, fields.getString(key))
            }
        }
    }.getOrDefault(emptyMap())

    fun suggestions(context: Context, documentId: String, fieldKey: String): List<String> = runCatching {
        val values = readRoot(context).getJSONObject("documents")
            .optJSONObject(documentId)?.optJSONObject("suggestions")?.optJSONArray(fieldKey)
            ?: return emptyList()
        (0 until values.length()).map { values.getString(it) }
    }.getOrDefault(emptyList())

    /** Explicit refresh for future content updates; does not touch user records. */
    @Synchronized
    fun refresh(context: Context) {
        val target = contentFile(context)
        val temp = File(target.parentFile, "$FILE_NAME.tmp")
        context.assets.open(ASSET_PATH).use { input -> temp.outputStream().use(input::copyTo) }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        cached = null
    }
}
