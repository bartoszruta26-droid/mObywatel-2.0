// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QwenMcpAgentProfileTest {
    private val defaultId = QwenMcpAgentProfile.DEFAULT_MODEL_ID
    private val alternative = "fixture/alternate.gguf"

    @Test fun defaultIsSelectedOnlyWhenPresentAndNoValidSavedPreference() {
        val available = listOf(defaultId, alternative)
        assertEquals(defaultId, QwenMcpAgentProfile.preferredModel(null, available))
        assertEquals(defaultId, QwenMcpAgentProfile.preferredModel("missing", available))
        assertEquals(alternative, QwenMcpAgentProfile.preferredModel(alternative, available))
        assertNull(QwenMcpAgentProfile.preferredModel(null, listOf(alternative)))
    }

    @Test fun discoveryPreferenceIsNotRuntimeReadiness() {
        assertTrue(publicQwenVariants.any { it.id == defaultId })
        assertEquals("SKELETON_ONLY", QwenMcpAgentProfile.STATUS)
        assertFalse(QwenMcpAgentProfile.inferenceAvailable)
        assertFalse(QwenMcpAgentProfile.autonomousExecutionAvailable)
    }

    @Test fun agentReturnsOnlyKnownReadOnlyMetadata() {
        val agent = QwenMcpAgent("fixture-version")
        assertEquals("fixture-version", agent.readMetadata("get_app_version")?.getString("version"))
        val capability = requireNotNull(agent.readMetadata("get_capabilities"))
        assertEquals("LOCAL_ONLY", capability.getString("transport"))
        val profile = capability.getJSONObject("agentProfile")
        assertEquals(defaultId, profile.getString("defaultModelId"))
        assertEquals("SKELETON_ONLY", profile.getString("status"))
        assertFalse(profile.getBoolean("inferenceAvailable"))
        assertFalse(profile.getBoolean("autonomousExecutionAvailable"))
        assertFalse(capability.getBoolean("remoteExecution"))
        assertTrue(capability.getBoolean("handoffRequiresUserConfirmation"))
        assertNull(agent.readMetadata("unknown"))
        assertNull(agent.readMetadata("generate"))
        assertNull(agent.readMetadata("read_documents"))
        assertEquals(listOf("get_app_version", "get_capabilities"), QwenMcpAgentProfile.metadataTools)
    }
}
