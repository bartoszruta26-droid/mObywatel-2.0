// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.json.JSONArray
import org.json.JSONObject

/**
 * Read-only structural validation of the known auxiliary archives before
 * profile or store mutation. Individual stores still validate content,
 * identifiers, file digests, ownership and device-specific constraints.
 */
internal object RestoreArchivePreflight {
    private val mapSections = setOf("churchDocumentArchive", "familyEntityDocumentArchive", "officialDocumentArchive")
    private val arraySections = mapOf(
        "signedPdfArchive" to listOf("documents"),
        "brandAssetArchive" to listOf("assets", "assignments"),
        "professionalQualificationArchive" to listOf("professions", "files"),
        "familyHealthArchive" to listOf("children"),
        "medicalHistoryArchive" to listOf("entries"),
        "importedAttachmentArchive" to listOf("documents"),
        "originalAttachmentArchive" to listOf("attachments"),
        "identityDocumentsArchive" to listOf("assets"),
        "localRegistryArchive" to listOf("entries"),
        "activityHistoryArchive" to listOf("entries")
    )

    fun validate(incoming: Map<String, String>) {
        for (section in mapSections) {
            incoming[section]?.let { raw ->
                validateSection(section) {
                    parseDocumentFields(raw)
                }
            }
        }
        for ((section, arrays) in arraySections) {
            val raw = incoming[section] ?: continue
            validateSection(section) {
                val root = JSONObject(raw)
                require(root.opt("version")?.toString()?.toIntOrNull() == 1)
                for (name in arrays) {
                    // Historic exports may omit optional arrays, but not supply
                    // malformed values that would otherwise be silently ignored.
                    val items = optionalArray(root, name)
                    require(section != "originalAttachmentArchive" || root.has(name))
                    for (i in 0 until items.length()) {
                        val item = items.getJSONObject(i)
                        if (section == "familyHealthArchive") {
                            val vaccines = optionalArray(item, "vaccines")
                            for (j in 0 until vaccines.length()) vaccines.getJSONObject(j)
                        }
                        if (section == "medicalHistoryArchive") {
                            val images = optionalArray(item, "images")
                            for (j in 0 until images.length()) require(images.get(j) is String)
                        }
                    }
                }
                if (section == "identityDocumentsArchive") {
                    for (name in listOf("orgs", "signatures", "templates")) {
                        if (!root.has(name)) continue
                        val items = JSONArray(root.getString(name))
                        for (i in 0 until items.length()) items.getJSONObject(i)
                    }
                }
            }
        }
    }

    /** Shared parser for the three unversioned document-field map stores. */
    fun parseDocumentFields(raw: String): Map<String, Map<String, String>> {
        val root = JSONObject(raw)
        val restored = linkedMapOf<String, Map<String, String>>()
        root.keys().forEach { id ->
            require(id.matches(Regex("[A-Za-z0-9_-]{1,96}"))) { "Nieprawidłowy identyfikator dokumentu." }
            val item = root.getJSONObject(id)
            val fields = linkedMapOf<String, String>()
            item.keys().forEach { key ->
                require(key.isNotBlank() && key.length <= 256) { "Nieprawidłowa nazwa pola dokumentu." }
                fields[key] = item.getString(key)
            }
            restored[id] = fields
        }
        return restored
    }

    private fun optionalArray(root: JSONObject, name: String): JSONArray =
        if (root.has(name)) root.getJSONArray(name) else JSONArray()

    private inline fun validateSection(section: String, block: () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
            // Parser errors may contain private values; do not surface them.
            throw IllegalArgumentException("Nieprawidłowa struktura sekcji archiwum: $section.")
        }
    }
}
