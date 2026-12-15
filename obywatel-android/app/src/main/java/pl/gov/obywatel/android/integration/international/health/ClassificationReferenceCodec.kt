// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.json.JSONObject

/** User-imported reference metadata only. It never authenticates the classification label. */
internal object ClassificationReferenceCodec {
    private const val VERSION = 1
    private const val MAX_CHARS = 4096

    fun encode(reference: HealthClassificationReference): String = JSONObject()
        .put("schemaVersion", VERSION)
        .put("system", reference.system.name)
        .put("release", reference.release)
        .put("code", reference.code)
        .put("originalLabel", reference.originalLabel)
        .put("language", reference.language)
        .toString()

    fun decode(raw: String): HealthClassificationReference? {
        if (raw.length > MAX_CHARS) return null
        return runCatching {
            val json = JSONObject(raw)
            require(json.opt("schemaVersion") == VERSION)
            fun string(key: String) = json.opt(key) as? String ?: error("Missing or non-string field")
            val system = HealthReferenceSystem.valueOf(string("system"))
            HealthClassificationReference(system, string("release"), string("code"), string("originalLabel"), string("language"))
        }.getOrNull()
    }
}
