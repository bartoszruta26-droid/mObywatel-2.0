// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import java.net.URI
import java.util.Locale

/** Describes a WHO API v2 metadata request. No HTTP, credentials or automatic patient data transfer. */
internal data class WhoReleaseRequest private constructor(
    val system: HealthReferenceSystem, val release: String, val language: String
) {
    val endpoint: URI get() {
        val linearization = if (system == HealthReferenceSystem.ICD11) "mms" else "icf"
        return URI("https", "id.who.int", "/icd/release/11/$release/$linearization", null)
    }
    val headers: Map<String, String> get() = mapOf("API-Version" to "v2", "Accept" to "application/json", "Accept-Language" to language)
    companion object {
        private val releasePattern = Regex("20[0-9]{2}-(0[1-9]|1[0-2])")
        fun create(system: HealthReferenceSystem, release: String, language: String): WhoReleaseRequest? {
            if (system != HealthReferenceSystem.ICD11 && system != HealthReferenceSystem.ICF) return null
            val version = release.trim()
            val lang = language.trim().lowercase(Locale.ROOT)
            if (!releasePattern.matches(version) || !lang.matches(Regex("[a-z]{2}"))) return null
            return WhoReleaseRequest(system, version, lang)
        }
    }
}

/** Snapshot of documented published language availability, not a live API response.
 * New releases must be checked against the WHO documentation. */
internal object Who2026ReleaseLanguages {
    const val RELEASE = "2026-01"
    private val mms = setOf("ar","zh","cs","en","fr","kk","la","pt","ru","sk","es","sv","tr","uz")
    private val icf = setOf("hy","zh","cs","en","et","fi","fr","it","mn","pt","ru","sk","es","tr","uk")
    fun published(system: HealthReferenceSystem): List<String> = when (system) {
        HealthReferenceSystem.ICD11 -> mms.sorted()
        HealthReferenceSystem.ICF -> icf.sorted()
        else -> emptyList()
    }
    fun prerelease(system: HealthReferenceSystem): List<String> = if (system == HealthReferenceSystem.ICD11) listOf("de") else emptyList()
    fun documentation(): String = "https://icd.who.int/docs/icd-api/SupportedClassifications/"
}
