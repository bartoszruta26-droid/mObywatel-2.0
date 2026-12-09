package pl.gov.obywatel.android

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class DocumentGroupConfiguration(
    val groups: List<String>,
    val assignments: Map<String, String>
)

private const val DOCUMENT_GROUP_PREFS = "document_group_catalog"
private const val DOCUMENT_GROUPS_KEY = "groups"
private const val DOCUMENT_GROUP_ASSIGNMENTS_KEY = "assignments"
private val encryptedDocumentGroups = EncryptedFieldMapStore("owd.document.groups.v1", "document-groups.enc")

@Synchronized private fun readEncryptedDocumentGroups(context: Context): Map<String, String> {
    val prefs = context.getSharedPreferences(DOCUMENT_GROUP_PREFS, Context.MODE_PRIVATE)
    val existing = encryptedDocumentGroups.loadStrict(context)["groups"]
    if (existing != null) {
        if (prefs.all.isNotEmpty()) check(prefs.edit().clear().commit())
        return existing
    }
    val migrated = mapOf(DOCUMENT_GROUPS_KEY to prefs.getString(DOCUMENT_GROUPS_KEY, "[]").orEmpty(),
        DOCUMENT_GROUP_ASSIGNMENTS_KEY to prefs.getString(DOCUMENT_GROUP_ASSIGNMENTS_KEY, "{}").orEmpty())
    JSONArray(migrated.getValue(DOCUMENT_GROUPS_KEY))
    JSONObject(migrated.getValue(DOCUMENT_GROUP_ASSIGNMENTS_KEY))
    encryptedDocumentGroups.save(context, mapOf("groups" to migrated))
    if (prefs.all.isNotEmpty()) check(prefs.edit().clear().commit())
    return migrated
}
private val legacyDocumentGroupNames = mapOf(
    "Służba wojskowa" to "Służba zbrojna",
    "Dokumenty osobiste i tożsamościowe" to "Służba osobista",
    "Dokumenty kościelne" to "Służba kościelna",
    "Dokumenty rodowe i rodzinne" to "Służba rodowa",
    "Dokumenty finansowe" to "Służba finansowa",
    "Dokumenty publiczne i obywatelskie" to "Służba państwowa",
    "Dokumenty firmowe i podmiotowe" to "Służba gospodarcza",
    "Dokumenty fundacji" to "Służba fundacyjna",
    "Dokumenty Fundacji – opieka i świadczenia" to "Służba fundacyjna",
    "Dokumenty przedsiębiorstwa" to "Służba gospodarcza",
    "Dokumenty stowarzyszenia" to "Służba stowarzyszeniowa",
    "Dokumenty zawodowe i edukacyjne" to "Służba zawodowa",
    "Dokumenty cywilne i urzędowe" to "Służba cywilna",
    "Dokumenty zdrowotne i rodzinne" to "Służba zdrowotna",
    "Pliki i pozostałe dokumenty" to "Zasoby i dokumenty własne"
)

internal fun migrateDocumentGroupName(name: String): String =
    legacyDocumentGroupNames[name] ?: name

internal fun migrateDocumentGroupAssignment(documentId: String, group: String): String = when {
    documentId == "payment_account_foundation" && group == "Służba gospodarcza" -> "Służba fundacyjna"
    documentId == "payment_account_association" && group == "Służba gospodarcza" -> "Służba stowarzyszeniowa"
    documentId == "organization_foundation" && group == "Służba gospodarcza" -> "Służba fundacyjna"
    documentId.startsWith("foundation_care_") || documentId == "foundation_farm_work_incapacity_certificate" -> "Służba fundacyjna"
    documentId == "organization_association" && group == "Służba gospodarcza" -> "Służba stowarzyszeniowa"
    else -> group
}


@Synchronized internal fun loadDocumentGroupConfiguration(context: Context): DocumentGroupConfiguration {
    val saved = readEncryptedDocumentGroups(context)
    val savedGroups = runCatching {
        val array = JSONArray(saved.getValue(DOCUMENT_GROUPS_KEY))
        buildList { for (index in 0 until array.length()) add(array.optString(index).trim()) }
    }.getOrDefault(emptyList())
    val groups = (documentVisibilityGroupOrder + savedGroups.map(::migrateDocumentGroupName))
        .filter { it.isNotBlank() }
        .distinct()
    val savedAssignments = runCatching {
        val json = JSONObject(saved.getValue(DOCUMENT_GROUP_ASSIGNMENTS_KEY))
        buildMap {
            json.keys().forEach { id -> put(id, migrateDocumentGroupName(json.optString(id))) }
        }
    }.getOrDefault(emptyMap())
    val assignments = documentDisplayOptions.distinctBy { it.first }.associate { (id, _, _) ->
        val defaultGroup = documentVisibilityGroup(id)
        val migratedAssignment = savedAssignments[id]?.let { migrateDocumentGroupAssignment(id, it) }
        val selected = migratedAssignment?.takeIf { it in groups } ?: defaultGroup
        id to selected
    }
    return DocumentGroupConfiguration(groups, assignments)
}

@Synchronized internal fun saveDocumentGroupConfiguration(
    context: Context,
    configuration: DocumentGroupConfiguration
) {
    val documentIds = documentDisplayOptions.map { it.first }.toSet()
    val groups = configuration.groups.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    require(groups.isNotEmpty()) { "Katalog musi zawierać co najmniej jedną grupę." }
    val assignments = documentIds.associateWith { id ->
        configuration.assignments[id]?.takeIf { it in groups } ?: documentVisibilityGroup(id)
            .takeIf { it in groups } ?: groups.first()
    }
    readEncryptedDocumentGroups(context)
    encryptedDocumentGroups.save(context, mapOf("groups" to mapOf(
        DOCUMENT_GROUPS_KEY to JSONArray(groups).toString(),
        DOCUMENT_GROUP_ASSIGNMENTS_KEY to JSONObject(assignments).toString()
    )))
    runCatching { AutomaticRecoveryStore.request(context) }
}

internal fun exportDocumentGroupConfiguration(context: Context): String {
    val configuration = loadDocumentGroupConfiguration(context)
    return JSONObject().apply {
        put("schemaVersion", 1)
        put("groups", JSONArray(configuration.groups))
        put("assignments", JSONObject(configuration.assignments))
    }.toString()
}

internal fun parseDocumentGroupConfiguration(raw: String): DocumentGroupConfiguration {
    val root = JSONObject(raw)
    val version = if (root.has("schemaVersion")) root.opt("schemaVersion")?.toString()?.toIntOrNull() else 1
    require(version == 1) { "Nieobsługiwana wersja konfiguracji grup dokumentów." }
    val groupsArray = root.optJSONArray("groups") ?: error("Archiwum nie zawiera listy grup dokumentów.")
    val groups = buildList {
        for (index in 0 until groupsArray.length()) add(groupsArray.optString(index).trim())
    }
    require(groups.isNotEmpty() && groups.all { it.isNotBlank() } && groups.distinct().size == groups.size) {
        "Archiwum zawiera nieprawidłową listę grup dokumentów."
    }
    require(documentVisibilityGroupOrder.filterNot { it == HIGHER_EDUCATION_GROUP }.all { it in groups }) {
        "Archiwum nie zawiera wszystkich standardowych grup dokumentów."
    }
    val rawAssignments = root.optJSONObject("assignments")
        ?: error("Archiwum nie zawiera przypisań dokumentów do grup.")
    val knownIds = documentDisplayOptions.map { it.first }.toSet()
    val assignments = buildMap {
        rawAssignments.keys().forEach { id ->
            val group = rawAssignments.optString(id).trim()
            require(id in knownIds && group in groups) {
                "Archiwum zawiera nieprawidłowe przypisanie grupy dla dokumentu: $id."
            }
            put(id, group)
        }
    }
    return DocumentGroupConfiguration((groups + HIGHER_EDUCATION_GROUP).distinct(), assignments)
}

internal fun importDocumentGroupConfiguration(context: Context, raw: String) {
    val configuration = parseDocumentGroupConfiguration(raw)
    saveDocumentGroupConfiguration(context, configuration)
    val restored = loadDocumentGroupConfiguration(context)
    require(restored.groups == configuration.groups && configuration.assignments.all { (id, group) -> restored.assignments[id] == group }) {
        "Weryfikacja importu konfiguracji grup dokumentów nie powiodła się."
    }
}

internal fun addDocumentGroup(
    configuration: DocumentGroupConfiguration,
    name: String
): DocumentGroupConfiguration {
    val normalized = name.trim()
    require(normalized.isNotBlank()) { "Podaj nazwę nowej grupy." }
    require(configuration.groups.none { it.equals(normalized, ignoreCase = true) }) {
        "Grupa o tej nazwie już istnieje."
    }
    return configuration.copy(groups = configuration.groups + normalized)
}

internal fun assignDocumentToGroup(
    configuration: DocumentGroupConfiguration,
    documentId: String,
    group: String
): DocumentGroupConfiguration {
    require(documentDisplayOptions.any { it.first == documentId }) { "Nieznany dokument: $documentId" }
    require(group in configuration.groups) { "Nieznana grupa: $group" }
    return configuration.copy(assignments = configuration.assignments + (documentId to group))
}
