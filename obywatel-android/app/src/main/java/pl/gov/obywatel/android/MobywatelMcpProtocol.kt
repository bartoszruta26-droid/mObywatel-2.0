// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONArray
import org.json.JSONObject
import pl.gov.obywatel.android.ai.catalog.StrictJsonObjectDecoder

/** A deliberately small MCP 2025-11-25 JSON-only profile.
 * The protocol layer cannot access Android stores, launch activities or execute code. */
internal class MobywatelMcpProtocol(private val appVersion: String) {
    companion object {
        const val VERSION = "2025-11-25"
        const val MAX_BYTES = 4096

        /** Absent headers are permitted by the stateless compatibility profile.
         * An explicitly unsupported or duplicated version is never accepted. */
        fun supportsVersionHeader(values: List<String>?): Boolean =
            values == null || values == listOf(VERSION)

    }

    private fun response(id: Any, value: JSONObject) =
        JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", value)

    private fun error(id: Any, code: Int, message: String) =
        JSONObject().put("jsonrpc", "2.0").put("id", id)
            .put("error", JSONObject().put("code", code).put("message", message))

    private fun descriptor(name: String, description: String) =
        JSONObject().put("name", name).put("description", description)
            .put("inputSchema", JSONObject().put("type", "object")
                .put("properties", JSONObject()).put("additionalProperties", false))
            .put("annotations", JSONObject().put("readOnlyHint", true)
                .put("destructiveHint", false).put("openWorldHint", false))

    private fun toolList() = JSONObject().put("tools", JSONArray()
        .put(descriptor("get_app_version", "Version of this running application."))
        .put(descriptor("get_capabilities", "Supported local user-mediated UI handoff actions.")))

    private fun toolResult(data: JSONObject) = JSONObject()
        .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", data.toString())))
        .put("structuredContent", data)

    private fun capabilities() = JSONObject()
        .put("transport", "LOCAL_ONLY")
        .put("remoteExecution", false)
        .put("handoffActions", JSONArray().put("SHOW_MESSAGE").put("OPEN_APP"))
        .put("handoffRequiresUserConfirmation", true)

    /** Null denotes an accepted notification; nothing is executed on its arrival. */
    fun handle(bytes: ByteArray): JSONObject? {
        val root = try { StrictJsonObjectDecoder.decodeObject(bytes, MAX_BYTES, "MCP") }
        catch (_: Exception) { return error(JSONObject.NULL, -32700, "Invalid JSON") }
        val id = root.opt("id")
        val validId = id is String || id is Int || id is Long
        if (root.opt("jsonrpc") != "2.0" || root.opt("method") !is String ||
            root.keys().asSequence().any { it !in setOf("jsonrpc", "id", "method", "params") } ||
            (root.has("id") && !validId)) return error(JSONObject.NULL, -32600, "Invalid request")
        val method = root.getString("method")
        val params = root.optJSONObject("params")
        if (root.has("params") && params == null)
            return error(id ?: JSONObject.NULL, -32602, "Invalid params")
        if (!root.has("id")) {
            return if (method == "notifications/initialized" || method == "notifications/cancelled") null
            else error(JSONObject.NULL, -32600, "Unsupported notification")
        }
        val requestId = requireNotNull(id)
        return when (method) {
            "initialize" -> {
                if (params?.opt("protocolVersion") !is String ||
                    params.optString("protocolVersion").isBlank() ||
                    params.optJSONObject("capabilities") == null ||
                    params.optJSONObject("clientInfo")?.let { info ->
                        info.opt("name") is String && info.optString("name").isNotBlank() &&
                            info.opt("version") is String && info.optString("version").isNotBlank()
                    } != true)
                    error(requestId, -32602, "Invalid params")
                else response(requestId, JSONObject().put("protocolVersion", VERSION)
                    .put("capabilities", JSONObject().put("tools", JSONObject()))
                    .put("serverInfo", JSONObject().put("name", "mobywatel-local")
                        .put("version", appVersion)))
            }
            "ping" -> response(requestId, JSONObject())
            "tools/list" -> {
                if (params != null && params.length() != 0)
                    error(requestId, -32602, "Invalid params")
                else response(requestId, toolList())
            }
            "tools/call" -> {
                val name = params?.opt("name")
                val args = params?.optJSONObject("arguments")
                if (params == null || name !is String ||
                    params.keys().asSequence().any { it !in setOf("name", "arguments") } ||
                    (params.has("arguments") && args == null) ||
                    (args != null && args.length() != 0))
                    error(requestId, -32602, "Invalid params")
                else when (name) {
                    "get_app_version" -> response(requestId, toolResult(JSONObject().put("version", appVersion)))
                    "get_capabilities" -> response(requestId, toolResult(capabilities()))
                    else -> error(requestId, -32602, "Unknown tool")
                }
            }
            else -> error(requestId, -32601, "Method not found")
        }
    }
}
