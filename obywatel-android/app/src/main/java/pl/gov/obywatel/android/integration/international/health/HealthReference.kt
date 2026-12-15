// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.json.JSONObject

internal enum class HealthReferenceSystem(val officialUrl: String) {
    ICD11("https://icd.who.int/"),
    ICF("https://www.who.int/standards/classifications/icf"),
    SMART_TRUST("https://smart.who.int/trust/"),
    GDHCN("https://www.who.int/initiatives/global-digital-health-certification-network"),
    FHIR_R4("https://hl7.org/fhir/R4/")
}

/** Reference metadata only; no diagnosis, translation or assertion of official validation. */
internal data class HealthClassificationReference(
    val system: HealthReferenceSystem,
    val release: String,
    val code: String,
    val originalLabel: String,
    val language: String
) {
    init {
        require(system == HealthReferenceSystem.ICD11 || system == HealthReferenceSystem.ICF)
        require(release.isNotBlank() && release.length <= 64)
        require(code.isNotBlank() && code.length <= 64 && code.none(Char::isISOControl))
        require(originalLabel.isNotBlank() && originalLabel.length <= 1024)
        require(language.matches(Regex("[A-Za-z]{2,8}(-[A-Za-z0-9]{1,8})*")))
    }
}

internal data class FhirBundleSummary(val bundleType: String, val counts: Map<String, Int>, val totalEntries: Int)

/** Local structural preview only. Not a FHIR schema validator, not a medical assessment.
 * Never returns patient identifiers, names, clinical values or the raw payload.
 */
internal object FhirBundlePreview {
    private const val MAX_CHARS = 500_000
    private const val MAX_ENTRIES = 1000
    private val supportedTypes = setOf("Patient", "Immunization", "Observation")
    private val bundleTypes = setOf("document", "message", "transaction", "transaction-response",
        "batch", "batch-response", "history", "searchset", "collection")

    fun summarize(raw: String): FhirBundleSummary? {
        if (raw.length > MAX_CHARS) return null
        return runCatching {
            val root = JSONObject(raw)
            require(root.opt("resourceType") == "Bundle")
            val type = root.opt("type") as? String ?: error("Missing bundle type")
            require(type in bundleTypes)
            val entries = if (root.has("entry")) root.getJSONArray("entry") else org.json.JSONArray()
            require(entries.length() <= MAX_ENTRIES)
            val counts = linkedMapOf<String, Int>()
            for (i in 0 until entries.length()) {
                val resource = entries.getJSONObject(i).getJSONObject("resource")
                val kind = resource.opt("resourceType") as? String ?: error("Missing resource type")
                require(kind in supportedTypes)
                counts[kind] = (counts[kind] ?: 0) + 1
            }
            FhirBundleSummary(type, counts.toMap(), entries.length())
        }.getOrNull()
    }
}
