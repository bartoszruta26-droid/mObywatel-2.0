// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.json.JSONObject

internal enum class FhirReviewStatus { PREVIEW_AVAILABLE, TOO_LARGE, INVALID_STRUCTURE, UNSUPPORTED_BUNDLE_TYPE, UNSUPPORTED_RESOURCE }
internal data class FhirLocalReviewResult(val status: FhirReviewStatus, val summary: FhirBundleSummary? = null)

/** Read-only structural review of a limited collection/search result. Not clinical validation.
 * Transaction, message and document bundles require a different workflow. */
internal object FhirLocalReview {
    private const val MAX_CHARS = 500_000
    private const val MAX_ENTRIES = 1000
    private val supportedResources = setOf("Patient", "Immunization", "Observation")
    private val acceptedBundleTypes = setOf("collection", "searchset")

    fun inspect(raw: String): FhirLocalReviewResult {
        if (raw.length > MAX_CHARS) return result(FhirReviewStatus.TOO_LARGE)
        return try {
            val root = JSONObject(raw)
            if (root.opt("resourceType") != "Bundle") return result(FhirReviewStatus.INVALID_STRUCTURE)
            val type = root.opt("type") as? String ?: return result(FhirReviewStatus.INVALID_STRUCTURE)
            if (type !in acceptedBundleTypes) return result(FhirReviewStatus.UNSUPPORTED_BUNDLE_TYPE)
            val entries = if (root.has("entry")) root.getJSONArray("entry") else org.json.JSONArray()
            if (entries.length() > MAX_ENTRIES) return result(FhirReviewStatus.TOO_LARGE)
            val counts = linkedMapOf<String, Int>()
            for (i in 0 until entries.length()) {
                val entry = entries.getJSONObject(i)
                if (entry.has("request") || entry.has("response")) return result(FhirReviewStatus.UNSUPPORTED_BUNDLE_TYPE)
                val resource = entry.getJSONObject("resource")
                val kind = resource.opt("resourceType") as? String ?: return result(FhirReviewStatus.INVALID_STRUCTURE)
                if (kind !in supportedResources) return result(FhirReviewStatus.UNSUPPORTED_RESOURCE)
                counts[kind] = (counts[kind] ?: 0) + 1
            }
            FhirLocalReviewResult(FhirReviewStatus.PREVIEW_AVAILABLE, FhirBundleSummary(type, counts.toMap(), entries.length()))
        } catch (_: Exception) {
            result(FhirReviewStatus.INVALID_STRUCTURE)
        }
    }

    private fun result(status: FhirReviewStatus) = FhirLocalReviewResult(status)
}
