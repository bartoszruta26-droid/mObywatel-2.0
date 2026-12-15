// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class MobywatelMcpProtocolTest {
    private val protocol = MobywatelMcpProtocol("test-version")
    private fun call(method: String, params: JSONObject? = null): JSONObject {
        val root = JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method)
        if (params != null) root.put("params", params)
        return requireNotNull(protocol.handle(root.toString().toByteArray(Charsets.UTF_8)))
    }

    private fun initializationParams() = JSONObject()
        .put("protocolVersion", MobywatelMcpProtocol.VERSION)
        .put("capabilities", JSONObject())
        .put("clientInfo", JSONObject().put("name", "fixture").put("version", "1"))

    @Test fun rejectsIncompleteInitialization() {
        for (params in listOf(JSONObject(), JSONObject().put("protocolVersion", "2025-11-25"),
            initializationParams().put("capabilities", true),
            initializationParams().put("clientInfo", JSONObject()),
            initializationParams().put("protocolVersion", ""))) {
            assertEquals(-32602, call("initialize", params).getJSONObject("error").getInt("code"))
        }
    }

    @Test fun explicitProtocolHeaderMustMatchExactly() {
        assertTrue(MobywatelMcpProtocol.supportsVersionHeader(null))
        assertTrue(MobywatelMcpProtocol.supportsVersionHeader(listOf(MobywatelMcpProtocol.VERSION)))
        assertFalse(MobywatelMcpProtocol.supportsVersionHeader(emptyList()))
        assertFalse(MobywatelMcpProtocol.supportsVersionHeader(listOf("2025-03-26")))
        assertFalse(MobywatelMcpProtocol.supportsVersionHeader(List(2) { MobywatelMcpProtocol.VERSION }))
    }

    @Test fun initializeAndPing() {
        val init = call("initialize", initializationParams())
        assertEquals(1, init.getInt("id"))
        assertEquals("2025-11-25", init.getJSONObject("result").getString("protocolVersion"))
        assertTrue(call("ping").has("result"))
    }

    @Test fun onlyTwoReadOnlyToolsAreAdvertised() {
        val tools = call("tools/list").getJSONObject("result").getJSONArray("tools")
        assertEquals(2, tools.length())
        val names = (0 until tools.length()).map { index ->
            val tool = tools.getJSONObject(index)
            assertTrue(tool.getJSONObject("annotations").getBoolean("readOnlyHint"))
            tool.getString("name")
        }
        assertEquals(listOf("get_app_version", "get_capabilities"), names)
    }

    @Test fun versionAndCapabilitiesDoNotClaimRemoteExecution() {
        val version = call("tools/call", JSONObject().put("name", "get_app_version"))
        assertEquals("test-version", version.getJSONObject("result").getJSONObject("structuredContent").getString("version"))
        val capabilities = call("tools/call", JSONObject().put("name", "get_capabilities"))
            .getJSONObject("result").getJSONObject("structuredContent")
        assertEquals("LOCAL_ONLY", capabilities.getString("transport"))
        assertFalse(capabilities.getBoolean("remoteExecution"))
        assertTrue(capabilities.getBoolean("handoffRequiresUserConfirmation"))
        val agent = capabilities.getJSONObject("agentProfile")
        assertEquals(QwenMcpAgentProfile.DEFAULT_MODEL_ID, agent.getString("defaultModelId"))
        assertEquals("SKELETON_ONLY", agent.getString("status"))
        assertFalse(agent.getBoolean("inferenceAvailable"))
        assertFalse(agent.getBoolean("autonomousExecutionAvailable"))
    }

    @Test fun rejectsUnknownToolsAndNonEmptyArguments() {
        for (name in listOf("execute", "read_documents", "open_mail", "show_message")) {
            assertTrue(call("tools/call", JSONObject().put("name", name)).has("error"))
        }
        assertTrue(call("tools/call", JSONObject().put("name", "get_app_version")
            .put("arguments", JSONObject().put("extra", "fixture"))).has("error"))
        assertTrue(call("resources/list").has("error"))
    }

    @Test fun boundedStrictJsonAndNotification() {
        assertTrue(requireNotNull(protocol.handle(ByteArray(4097))).has("error"))
        assertTrue(requireNotNull(protocol.handle("""{"jsonrpc":"2.0","id":1,"id":2,"method":"ping"}"""
            .toByteArray())).has("error"))
        assertNull(protocol.handle("""{"jsonrpc":"2.0","method":"notifications/initialized"}""".toByteArray()))
        assertTrue(requireNotNull(protocol.handle("""{"jsonrpc":"2.0","id":true,"method":"ping"}"""
            .toByteArray())).has("error"))
    }
}
