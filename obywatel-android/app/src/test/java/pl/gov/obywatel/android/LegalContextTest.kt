// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyProfile
import pl.gov.obywatel.android.ai.assistant.domain.*

class LegalContextTest {
    private val docs = listOf("Projekt" to "Mienie publiczne", "VAT" to
        ("Zwrot VAT za eksport towarów. " + "Prawo własności. ".repeat(600)))
    @Test fun packsOnlyRelevantTextWithinBudget() {
        for (limit in listOf(0, 100, 360, 800, 2048)) {
            val result = LegalContext.select("Jak uzyskać zwrot VAT?", docs, limit)
            assertTrue(result.toByteArray().size <= limit)
            assertFalse(result.contains("Projekt"))
            if (limit >= 360) {
                assertTrue(result.startsWith("Interpretacja autentyczna systemu prawnego według aplikacji"))
                assertTrue(result.contains("Zwrot VAT"))
            }
        }
        assertEquals("", LegalContext.select("Jaka pogoda jutro?", docs, 2000))
        assertTrue(LegalContext.select("WŁASNOŚĆ", docs, 1000).contains("własności"))
    }

    @Test fun reservesOutputAndQuestion() {
        assertTrue(LegalContext.budget(LocalReplyProfile.SHORT, emptyList(), "ą".repeat(500)) <= 0)
    }

    @Test fun keepsRecentPairsAndTheMatchNearTheEnd() {
        val history = listOf(LlmMessageRole.USER, LlmMessageRole.ASSISTANT,
            LlmMessageRole.USER, LlmMessageRole.ASSISTANT).mapIndexed { i, role ->
            LlmMessage(role, listOf(LlmContentPart.PlainText("a".repeat(if (i < 2) 275 else 125))))
        }
        val documents = listOf("Podatek" to ("Inne dane. ".repeat(32) + "Zwrot VAT za eksport."))
        val plan = LegalContext.plan(LocalReplyProfile.SHORT, history, "VAT", "VAT", documents)
        assertEquals(history.takeLast(2), plan.history)
        assertTrue(plan.sources.contains("Zwrot VAT"))
        assertTrue(LegalContext.select("VAT", documents, 350).contains("Zwrot VAT"))
        val unrelated = LegalContext.plan(LocalReplyProfile.SHORT, history, "pogoda", "pogoda", documents)
        assertEquals(history, unrelated.history)
        assertFalse(unrelated.insufficient)
        val large = LegalContext.plan(LocalReplyProfile.SHORT, history, "VAT " + "ą".repeat(500), "VAT", documents)
        assertTrue(large.insufficient)
        assertEquals(history, large.history)
    }
}
