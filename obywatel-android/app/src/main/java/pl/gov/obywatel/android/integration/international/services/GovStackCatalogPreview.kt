// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.json.JSONObject

internal data class SandboxServiceEntry(val id: String, val title: String, val description: String)
internal data class SandboxServiceCatalog(val contractVersion: Int, val entries: List<SandboxServiceEntry>)

/** App-owned synthetic fixture schema, NOT a GovStack API specification.
 * No endpoint, credentials, invocation or administrative submission. */
internal object GovStackCatalogPreview {
    private val idPattern = Regex("[a-z0-9][a-z0-9-]{0,63}")
    fun decode(raw: String, request: SandboxRequest): SandboxServiceCatalog? {
        if (request.service != ExternalService.GOVSTACK ||
            request.dataKind != ExternalDataKind.SYNTHETIC ||
            ExternalIntegrationPolicy.evaluate(request) != IntegrationDecision.SANDBOX_ONLY ||
            raw.length > 100_000) return null
        return runCatching {
            val json = JSONObject(raw)
            require(json.opt("fixtureVersion") == 1 && json.opt("synthetic") == true)
            val rows = json.getJSONArray("services")
            require(rows.length() <= 100)
            val ids = mutableSetOf<String>()
            val entries = (0 until rows.length()).map { i ->
                val row = rows.getJSONObject(i)
                fun text(key: String, max: Int): String = (row.opt(key) as? String ?: error("Missing field")).also {
                    require(it.isNotBlank() && it.length <= max && it.none(Char::isISOControl))
                }
                val id = text("id", 64)
                require(idPattern.matches(id) && ids.add(id))
                SandboxServiceEntry(id, text("title", 120), text("description", 500))
            }
            SandboxServiceCatalog(1, entries)
        }.getOrNull()
    }
}
