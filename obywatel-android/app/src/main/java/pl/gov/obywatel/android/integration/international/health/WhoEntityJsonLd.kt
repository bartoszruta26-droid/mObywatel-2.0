// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.json.JSONObject
import java.net.URI

/** Local metadata from a user-selected JSON-LD response. The URI is not proof of authenticity.
 * No context resolution, HTTP, diagnosis, translation or code assignment. */
internal data class WhoEntityPreview(val entityId: String, val reference: HealthClassificationReference)

internal object WhoEntityJsonLd {
    fun decode(raw: String): WhoEntityPreview? {
        if (raw.length > 250_000) return null
        return runCatching {
            val root = JSONObject(raw)
            val id = root.opt("@id") as? String ?: error("Missing id")
            require(id.length <= 256)
            val uri = URI(id)
            require(uri.scheme in setOf("http", "https") && uri.host == "id.who.int")
            require(uri.userInfo == null && uri.port == -1 && uri.rawQuery == null && uri.rawFragment == null)
            val pattern = Regex("/icd/release/11/(20[0-9]{2}-(?:0[1-9]|1[0-2]))/(mms|icf)/([0-9]{1,20})")
            val match = pattern.matchEntire(uri.rawPath) ?: error("Not a supported linearization entity")
            val (release, linearization, _) = match.destructured
            val system = if (linearization == "mms") HealthReferenceSystem.ICD11 else HealthReferenceSystem.ICF
            val code = root.opt("code") as? String ?: error("No code")
            require(code.matches(Regex("[A-Za-z0-9][A-Za-z0-9.]{0,31}")))
            val title = root.getJSONObject("title")
            val label = title.opt("@value") as? String ?: error("No label")
            val language = title.opt("@language") as? String ?: error("No language")
            WhoEntityPreview(id, HealthClassificationReference(system, release, code, label, language))
        }.getOrNull()
    }
}
