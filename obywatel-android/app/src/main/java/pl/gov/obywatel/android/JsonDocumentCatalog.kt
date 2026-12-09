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

/** Built-in schema with explicit storage and graphic keys. Defaults contain only shipped
 * template text, never the contents of encrypted user records. */
internal data class BuiltinCatalogField(val key: String, val label: String, val graphicKey: String,
    val placeholder: String = "", val defaultValue: String = "") {
    fun json() = JSONObject().put("key", key).put("label", label).put("graphicKey", graphicKey)
        .put("placeholder", placeholder).put("default", defaultValue)
}

internal data class BuiltinCatalogDefinition(val id: String, val title: String, val section: String,
    val kind: String, val fields: List<BuiltinCatalogField>, val note: String = "") {
    fun json(group: String): JSONObject = JSONObject()
        .put("schemaVersion", 2).put("id", id).put("group", group).put("title", title)
        .put("section", section).put("kind", kind).put("note", note)
        .put("fields", JSONArray(fields.map { it.label }))
        .put("fieldDefinitions", JSONArray(fields.map { it.json() }))
        .put("defaults", JSONObject(fields.associate { it.key to it.defaultValue }))
    companion object {
        fun positional(id: String, title: String, section: String, kind: String,
                       labels: List<String>, note: String, graphicPrefix: String = "field_",
                       defaults: Map<String, String> = emptyMap()) =
            BuiltinCatalogDefinition(id, title, section, kind, labels.mapIndexed { i, label ->
                BuiltinCatalogField("f$i", label, "$graphicPrefix$i", defaultValue = defaults["f$i"].orEmpty())
            }, note)
        fun parse(root: JSONObject): BuiltinCatalogDefinition {
            require(root.getInt("schemaVersion") == 2)
            val a = root.getJSONArray("fieldDefinitions")
            val fields = (0 until a.length()).map { i ->
                val f = a.getJSONObject(i)
                BuiltinCatalogField(f.getString("key"), f.getString("label"), f.getString("graphicKey"),
                    f.getString("placeholder"), f.getString("default"))
            }
            require(fields.isNotEmpty() && fields.map { it.key }.distinct().size == fields.size)
            val labels = root.getJSONArray("fields")
            require(labels.length() == fields.size && fields.indices.all { labels.getString(it) == fields[it].label })
            val defaults = root.getJSONObject("defaults")
            require(defaults.keys().asSequence().toSet() == fields.map { it.key }.toSet())
            require(fields.all { defaults.getString(it.key) == it.defaultValue })
            return BuiltinCatalogDefinition(root.getString("id"), root.getString("title"), root.getString("section"),
                root.getString("kind"), fields, root.getString("note"))
        }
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

    /** Shipped church templates retain the compiled storage and graphic identities. */
    private fun bundledChurchDefinition(context: Context, fallback: BuiltinCatalogDefinition): BuiltinCatalogDefinition {
        return runCatching {
            val path = "content/documents/church/${fallback.id}.json"
            val root = context.assets.open(path).bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
            val parsed = BuiltinCatalogDefinition.parse(root)
            require(parsed.id == fallback.id && parsed.kind == fallback.kind && parsed.section == fallback.section)
            require(parsed.fields.map { Triple(it.key, it.label, it.graphicKey) } ==
                fallback.fields.map { Triple(it.key, it.label, it.graphicKey) })
            parsed
        }.getOrDefault(fallback)
    }

    /** Materialize every legacy generic catalog; specialized workflows retain dedicated code.
     * Files are materialized from shipped metadata, never from saved user records.
     * Static compatibility sources remain until build-time asset generation is completed. */
    @Synchronized fun synchronizeBuiltins(context: Context) {
        val asset = BundledOfficialContent.documents(context)
        val config = loadDocumentGroupConfiguration(context)
        val definitions = mutableListOf<BuiltinCatalogDefinition>()
        officialDocTypes.forEach { type ->
            val entry = asset.optJSONObject(type.id)
            val labels = entry?.optJSONArray("fields")?.let { a -> (0 until a.length()).map { a.getString(it) } }
                .orEmpty().ifEmpty { type.fields }
            val defaultsObject = entry?.optJSONObject("defaults")
            val defaults = defaultsObject?.let { d -> d.keys().asSequence().associateWith { d.getString(it) } }
                .orEmpty().ifEmpty { defaultOfficialDocumentFieldValues(type.id) }
            definitions.add(BuiltinCatalogDefinition.positional(type.id,
                entry?.optString("title")?.takeIf { it.isNotBlank() } ?: type.title, "", "official",
                labels, type.note, defaults = defaults))
        }
        privateSourceRecords.forEach { record ->
            definitions.add(BuiltinCatalogDefinition.positional(record.id, record.title, "", "source",
                record.fields, record.note, defaults = record.defaults))
        }
        definitions.addAll(churchBuiltinCatalogDefinitions().map { bundledChurchDefinition(context, it) })
        definitions.addAll(familyBuiltinCatalogDefinitions())
        val known = definitions.map { it.id }.toSet()
        documentDisplayOptions.distinctBy { it.first }.filterNot { it.first in known }.forEach { (id, title, _) ->
            val fields = documentEditorFieldDefinitions(id)
            if (fields.isNotEmpty() && !documentUsesDedicatedEditor(id)) {
                definitions.add(BuiltinCatalogDefinition(id, title, "", "profile",
                    fields.map { BuiltinCatalogField(it.key, it.label, it.key, it.placeholder) }))
            }
        }
        val variants = definitions.groupBy { it.id }
        val unique = definitions.distinctBy { it.id }
        val entries = unique.map { definition ->
            val group = config.assignments[definition.id] ?: documentVisibilityGroup(definition.id)
            val json = definition.json(group)
            val alternatives = variants.getValue(definition.id).filter { it.kind != definition.kind }.distinctBy { it.kind }
            if (alternatives.isNotEmpty()) json.put("variants", JSONObject().apply {
                alternatives.forEach { put(it.kind, it.json(group)) }
            })
            if (definition.kind == "official") asset.optJSONObject(definition.id)?.let { source ->
                source.optJSONObject("suggestions")?.let { json.put("suggestions", it) }
                if (source.has("templateMarkdown")) json.put("templateMarkdown", source.get("templateMarkdown"))
            }
            atomicWrite(file(builtin(context), definition.id), json)
            JsonDocumentTemplate(definition.id, group, definition.title, definition.fields.map { it.label },
                definition.fields.associate { it.key to it.defaultValue }, definition.note)
        }
        writeGroups(context, config, entries + customTemplates(context))
        atomicWrite(File(root(context), "documents/index.json"), JSONObject().put("schemaVersion", 2)
            .put("documents", JSONArray(unique.map { it.id }))
            .put("specialized", JSONArray(documentDisplayOptions.map { it.first }.distinct().filterNot { id -> id in unique.map { it.id }.toSet() })))
    }

    /** Read a compatible version-2 definition; reject any change of persistent field identity/order.
     * A stale or damaged file falls back to the compiled definition, not to empty fields. */
    @Synchronized fun resolveBuiltin(context: Context, fallback: BuiltinCatalogDefinition): BuiltinCatalogDefinition {
        val root = builtinEntry(context, fallback.id) ?: return fallback
        return runCatching {
            val entry = if (root.optString("kind") == fallback.kind) root
                else root.getJSONObject("variants").getJSONObject(fallback.kind)
            val parsed = BuiltinCatalogDefinition.parse(entry)
            require(parsed.id == fallback.id && parsed.kind == fallback.kind)
            require(parsed.fields.map { it.key to it.graphicKey } == fallback.fields.map { it.key to it.graphicKey })
            parsed
        }.getOrDefault(fallback)
    }

    fun profileFields(context: Context, id: String, title: String): List<DocumentEditorFieldDefinition> {
        val original = documentEditorFieldDefinitions(id)
        if (original.isEmpty()) return original
        val fallback = BuiltinCatalogDefinition(id, title, "", "profile",
            original.map { BuiltinCatalogField(it.key, it.label, it.key, it.placeholder) })
        return resolveBuiltin(context, fallback).fields.map { DocumentEditorFieldDefinition(it.key, it.label, it.placeholder) }
    }

    fun sourceRecord(context: Context, record: SourceRecord): SourceRecord {
        val fallback = BuiltinCatalogDefinition.positional(record.id, record.title, "", "source",
            record.fields, record.note, defaults = record.defaults)
        val definition = resolveBuiltin(context, fallback)
        return record.copy(title = definition.title, fields = definition.fields.map { it.label },
            defaults = definition.fields.associate { it.key to it.defaultValue }.filterValues { it.isNotEmpty() },
            note = definition.note)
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
