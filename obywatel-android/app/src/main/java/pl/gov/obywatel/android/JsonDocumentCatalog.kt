// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import pl.gov.obywatel.android.ai.catalog.StrictJsonObjectDecoder
import java.io.File
import java.security.MessageDigest

internal data class JsonDocumentTemplate(
    val id: String,
    val group: String,
    val title: String,
    val fields: List<String>,
    val defaults: Map<String, String>,
    val note: String
) {
    fun asSourceRecord() = SourceRecord(id, title, fields, defaults,
        "Prywatny szablon użytkownika — nie jest dokumentem wystawionym przez organ. " + note)
    fun toJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", 1)
        put("id", id)
        put("group", group)
        put("title", title)
        put("fields", JSONArray(fields))
        put("defaults", JSONObject(defaults))
        put("note", note)
    }
}

internal object JsonDocumentTemplateCodec {
    const val MAX_BYTES = 64 * 1024
    private val customId = Regex("custom_[a-z0-9][a-z0-9_]{0,62}")
    private val members = setOf("schemaVersion", "id", "group", "title", "fields", "defaults", "note")

    fun parseCustom(bytes: ByteArray): JsonDocumentTemplate {
        val root = StrictJsonObjectDecoder.decodeObject(bytes, MAX_BYTES, "szablon dokumentu")
        require(root.keys().asSequence().toSet() == members) { "Nieznane lub brakujące pola szablonu." }
        require(root.get("schemaVersion") == 1) { "Nieobsługiwana wersja szablonu." }
        fun string(key: String, limit: Int, empty: Boolean = false): String {
            val value = root.get(key) as? String ?: error("Nieprawidłowy typ pola: $key")
            require(value.length <= limit && (empty || value.isNotBlank()))
            return value
        }
        val id = string("id", 70)
        require(customId.matches(id)) { "Identyfikator musi mieć przedrostek custom_." }
        val title = string("title", 160)
        val group = string("group", 120)
        val note = string("note", 2048, true)
        val array = root.getJSONArray("fields")
        require(array.length() in 1..64)
        val fields = (0 until array.length()).map { index ->
            val field = array.get(index) as? String ?: error("Etykieta musi być tekstem.")
            require(field.isNotBlank() && field.length <= 160)
            field
        }
        val obj = root.getJSONObject("defaults")
        val defaults = obj.keys().asSequence().associateWith { key ->
            require(key in fields.indices.map { "f$it" })
            val value = obj.get(key) as? String ?: error("Wartość domyślna musi być tekstem.")
            require(value.length <= 2048)
            value
        }
        return JsonDocumentTemplate(id, group, title, fields, defaults, note)
    }
}

/** Only template metadata, never saved form values, attachments, or signing keys. */
internal object JsonDocumentCatalog {
    private const val MAX_CUSTOM = 128
    private val safeId = Regex("[a-zA-Z0-9_-]{1,120}")
    private fun root(context: Context) = File(context.filesDir, "document-catalog-v1")
    private fun builtin(context: Context) = File(root(context), "documents/builtin")
    private fun custom(context: Context) = File(root(context), "documents/custom")
    private fun file(dir: File, id: String): File {
        require(safeId.matches(id))
        return File(dir, "$id.json")
    }
    private fun atomicWrite(file: File, json: JSONObject) {
        file.parentFile?.mkdirs()
        val bytes = json.toString(2).toByteArray(Charsets.UTF_8)
        if (file.exists() && file.readBytes().contentEquals(bytes)) return
        val atomic = AtomicFile(file)
        val out = atomic.startWrite()
        try {
            out.write(bytes)
            atomic.finishWrite(out)
        } catch (failure: Exception) {
            atomic.failWrite(out)
            throw failure
        }
    }
    private fun groupKey(name: String): String = MessageDigest.getInstance("SHA-256")
        .digest(name.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }

    /** Legacy adapter; generic official/source forms are split into individually versioned files.
     * Built-in entries retain their IDs and existing encrypted record storage. */
    @Synchronized fun synchronizeBuiltins(context: Context) {
        val asset = context.assets.open("content/official_document_content.json").bufferedReader(Charsets.UTF_8).use {
            JSONObject(it.readText()).getJSONObject("documents")
        }
        val config = loadDocumentGroupConfiguration(context)
        val all = mutableListOf<JsonDocumentTemplate>()
        officialDocTypes.forEach { type ->
            val entry = asset.optJSONObject(type.id)
            val labels = entry?.optJSONArray("fields")?.let { a -> (0 until a.length()).map { a.getString(it) } }
                .orEmpty().ifEmpty { type.fields }
            val defaultsObject = entry?.optJSONObject("defaults")
            val defaults = defaultsObject?.let { d -> d.keys().asSequence().associateWith { d.getString(it) } }
                .orEmpty().ifEmpty { defaultOfficialDocumentFieldValues(type.id) }
            val template = JsonDocumentTemplate(type.id, config.assignments[type.id] ?: documentVisibilityGroup(type.id),
                entry?.optString("title")?.takeIf { it.isNotBlank() } ?: type.title, labels, defaults, type.note)
            val json = template.toJson()
            entry?.optJSONObject("suggestions")?.let { json.put("suggestions", it) }
            atomicWrite(file(builtin(context), type.id), json)
            all.add(template)
        }
        privateSourceRecords.forEach { record ->
            val template = JsonDocumentTemplate(record.id, config.assignments[record.id] ?: documentVisibilityGroup(record.id),
                record.title, record.fields, record.defaults, record.note)
            atomicWrite(file(builtin(context), record.id), template.toJson())
            all.add(template)
        }
        writeGroups(context, config, all + customTemplates(context))
    }

    private fun writeGroups(context: Context, config: DocumentGroupConfiguration, templates: List<JsonDocumentTemplate>) {
        val names = (config.groups + templates.map { it.group }).distinct()
        val groupList = JSONArray()
        names.forEach { name ->
            val id = groupKey(name)
            groupList.put(JSONObject().put("id", id).put("name", name))
            val ids = (config.assignments.filterValues { it == name }.keys +
                templates.filter { it.group == name }.map { it.id }).distinct()
            atomicWrite(File(root(context), "groups/$id.json"), JSONObject()
                .put("schemaVersion", 1).put("id", id).put("name", name).put("documentIds", JSONArray(ids)))
        }
        atomicWrite(File(root(context), "groups/index.json"), JSONObject().put("schemaVersion", 1).put("groups", groupList))
    }

    @Synchronized fun builtinEntry(context: Context, id: String): JSONObject? {
        val target = file(builtin(context), id)
        if (!target.exists()) return null
        return runCatching { JSONObject(AtomicFile(target).readFully().toString(Charsets.UTF_8)) }.getOrNull()
    }

    @Synchronized fun customTemplates(context: Context): List<JsonDocumentTemplate> =
        custom(context).listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
            .sortedBy { it.name }.take(MAX_CUSTOM).mapNotNull { f ->
                runCatching {
                    val parsed = JsonDocumentTemplateCodec.parseCustom(AtomicFile(f).readFully())
                    require(f.name == "${parsed.id}.json")
                    parsed
                }.getOrNull()
            }

    /** Call only after explicit on-device approval of the preview. No overwrite of built-ins or prior imports. */
    @Synchronized fun addCustom(context: Context, template: JsonDocumentTemplate) {
        val checked = JsonDocumentTemplateCodec.parseCustom(template.toJson().toString().toByteArray(Charsets.UTF_8))
        val target = file(custom(context), checked.id)
        require(!target.exists() && !file(builtin(context), checked.id).exists()) { "Identyfikator już istnieje." }
        require(documentDisplayOptions.none { it.first == checked.id })
        require(custom(context).listFiles { f -> f.name.endsWith(".json") }.orEmpty().size < MAX_CUSTOM) { "Limit szablonów." }
        atomicWrite(target, checked.toJson())
        // Group index is derived and can be rebuilt after a restart.
        synchronizeBuiltins(context)
    }
}
