// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AssistantSettingsPolicyTest {
    @Test fun workModesKeepLocalAndExternalRoutesSeparate() {
        assertTrue(AssistantWorkMode.LLM_ONLY.local)
        assertFalse(AssistantWorkMode.LLM_ONLY.autoPilot)
        assertTrue(AssistantWorkMode.LLM_AUTOPILOT.local)
        assertTrue(AssistantWorkMode.LLM_AUTOPILOT.autoPilot)
        assertFalse(AssistantWorkMode.AUTOPILOT_ONLY.local)
        assertTrue(AssistantWorkMode.AUTOPILOT_ONLY.autoPilot)
        assertEquals(AssistantWorkMode.LLM_ONLY, AssistantWorkMode.fromStored(null))
        assertEquals(AssistantWorkMode.LLM_ONLY, AssistantWorkMode.fromStored("unknown"))
        AssistantWorkMode.entries.forEach { assertEquals(it, AssistantWorkMode.fromStored(it.name)) }
    }

    @Test fun officialQwenDiscoveryEntriesAreUniqueAndSortedBySize() {
        assertEquals(20, publicQwenVariants.size)
        assertEquals(publicQwenVariants.size, publicQwenVariants.map { it.id }.toSet().size)
        assertEquals(publicQwenVariants.map { it.approxMb }.sorted(), publicQwenVariants.map { it.approxMb })
        assertTrue(publicQwenVariants.all { it.download.startsWith("https://huggingface.co/Qwen/") && it.filename.endsWith(".gguf") })
        assertTrue(publicQwenVariants.any { it.family.contains("0.5B") && it.quantization == "Q2_K" })
        assertTrue(publicQwenVariants.any { it.family.contains("0.6B") })
        assertTrue(publicQwenVariants.any { it.id == QwenMcpAgentProfile.DEFAULT_MODEL_ID })
        assertEquals(2, publicQwenVariants.count { it.family.contains("Coder") })
    }
    @Test fun defaultQwenDiscoveryLinksUseReviewedImmutableRevision() {
        val variant = publicQwenVariants.single { it.id == QwenMcpAgentProfile.DEFAULT_MODEL_ID }
        val revision = QwenMcpAgentProfile.DEFAULT_SOURCE_REVISION
        assertEquals("bf1da6ca8f02b444067db175f02a14e74f49c5c0", revision)
        assertEquals(revision, variant.sourceRevision)
        assertTrue(variant.source.contains("/blob/$revision/"))
        assertTrue(variant.download.contains("/resolve/$revision/"))
        assertEquals("${variant.family}/${variant.filename}", variant.id)
        assertTrue(publicQwenVariants.filter { it.id != variant.id }.all { it.sourceRevision == "main" })
        assertFalse(QwenMcpAgentProfile.inferenceAvailable)
    }
}
