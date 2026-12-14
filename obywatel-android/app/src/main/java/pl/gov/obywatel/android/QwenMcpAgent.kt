// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONArray
import org.json.JSONObject

/** The local metadata boundary used by MCP. No inference backend is installed.
 * Keep protocol validation and authorization independent of any future model. */
internal class QwenMcpAgent(private val appVersion: String) {
    fun readMetadata(name: String): JSONObject? = when (name) {
        "get_app_version" -> JSONObject().put("version", appVersion)
        "get_capabilities" -> JSONObject()
            .put("transport", "LOCAL_ONLY")
            .put("remoteExecution", false)
            .put("handoffActions", JSONArray().put("SHOW_MESSAGE").put("OPEN_APP"))
            .put("handoffRequiresUserConfirmation", true)
            .put("agentProfile", JSONObject()
                .put("defaultModelId", QwenMcpAgentProfile.DEFAULT_MODEL_ID)
                .put("status", QwenMcpAgentProfile.STATUS)
                .put("inferenceAvailable", QwenMcpAgentProfile.inferenceAvailable)
                .put("autonomousExecutionAvailable", QwenMcpAgentProfile.autonomousExecutionAvailable))
        else -> null
    }
}
