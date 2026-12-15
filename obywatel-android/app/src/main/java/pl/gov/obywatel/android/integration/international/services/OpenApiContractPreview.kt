// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.json.JSONObject

internal data class OpenApiContractSummary(val version: String, val title: String, val documentVersion: String, val pathCount: Int, val operationCount: Int)
internal enum class OpenApiPreviewStatus { AVAILABLE, TOO_LARGE, UNSUPPORTED_VERSION, INVALID_STRUCTURE }
internal data class OpenApiPreviewResult(val status: OpenApiPreviewStatus, val summary: OpenApiContractSummary? = null)

/** Structural preview only. Never resolves references, servers or external URLs, never calls operations. */
internal object OpenApiContractPreview {
    private val methods = setOf("get", "put", "post", "delete", "options", "head", "patch", "trace")
    private val versionPattern = Regex("3\\.[01]\\.[0-9]+")
    fun inspect(raw: String): OpenApiPreviewResult {
        if (raw.length > 250_000) return OpenApiPreviewResult(OpenApiPreviewStatus.TOO_LARGE)
        return try {
            val root = JSONObject(raw)
            val version = root.opt("openapi") as? String ?: return OpenApiPreviewResult(OpenApiPreviewStatus.INVALID_STRUCTURE)
            if (!versionPattern.matches(version)) return OpenApiPreviewResult(OpenApiPreviewStatus.UNSUPPORTED_VERSION)
            val info = root.getJSONObject("info")
            fun text(key: String, max: Int): String = (info.opt(key) as? String ?: error("Missing field")).also {
                require(it.isNotBlank() && it.length <= max && it.none(Char::isISOControl))
            }
            val paths = root.getJSONObject("paths")
            if (paths.length() > 200) return OpenApiPreviewResult(OpenApiPreviewStatus.TOO_LARGE)
            var pathCount = 0
            var operations = 0
            val iterator = paths.keys()
            while (iterator.hasNext()) {
                val key = iterator.next()
                if (key.startsWith("x-")) continue
                require(key.startsWith("/") && key.length <= 512 && key.none(Char::isISOControl))
                val item = paths.getJSONObject(key)
                pathCount++
                methods.forEach { method ->
                    if (item.has(method)) {
                        item.getJSONObject(method)
                        operations++
                    }
                }
            }
            OpenApiPreviewResult(OpenApiPreviewStatus.AVAILABLE, OpenApiContractSummary(version, text("title", 200), text("version", 80), pathCount, operations))
        } catch (_: Exception) { OpenApiPreviewResult(OpenApiPreviewStatus.INVALID_STRUCTURE) }
    }
}
