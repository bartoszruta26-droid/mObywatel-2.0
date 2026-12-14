// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.json.JSONObject

internal data class SyntheticAnswerSource(val label: String, val reference: String)
internal data class SyntheticAnswerPreview(val text: String, val sources: List<SyntheticAnswerSource>) {
    val verified: Boolean get() = false
}

/** App-owned test fixture schema; not the external GENIE API.
 * Treat all content as untrusted display text. No action execution or URL opening. */
internal object GenieResponsePreview {
    fun decode(raw: String, request: SandboxRequest): SyntheticAnswerPreview? {
        if (request.service != ExternalService.GENIE ||
            request.dataKind != ExternalDataKind.SYNTHETIC ||
            ExternalIntegrationPolicy.evaluate(request) != IntegrationDecision.SANDBOX_ONLY ||
            raw.length > 100_000) return null
        return runCatching {
            val root = JSONObject(raw)
            require(root.opt("fixtureVersion") == 1 && root.opt("synthetic") == true)
            fun string(obj: JSONObject, field: String, max: Int): String =
                (obj.opt(field) as? String ?: error("Missing text")).also {
                    require(it.isNotBlank() && it.length <= max)
                }
            val text = string(root, "text", 8000)
            val array = root.getJSONArray("sources")
            require(array.length() <= 20)
            val sources = (0 until array.length()).map { i ->
                val row = array.getJSONObject(i)
                SyntheticAnswerSource(string(row, "label", 200), string(row, "reference", 500))
            }
            SyntheticAnswerPreview(text, sources)
        }.getOrNull()
    }
}
