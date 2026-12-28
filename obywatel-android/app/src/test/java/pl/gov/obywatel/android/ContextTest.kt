// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.data.prepareLongPrompt

class ContextTest {
    @Test fun windowIsIndependentOfModel() {
        for (manual in contextSizes.drop(1)) {
            assertEquals(manual, ggufWindow(manual, 1024))
            assertEquals(manual, ggufWindow(manual, 8192))
        }
        assertEquals(8192, ggufWindow(0, 8192))
        assertEquals(4096, ggufWindow(-1, 4096))
    }

    @Test fun disabledLegalSourcesNeverReadDocuments() {
        val plan = LegalContext.optionalPlan(false,
            pl.gov.obywatel.android.ai.assistant.data.LocalReplyProfile.STANDARD,
            emptyList(), "Prawo", "Prawo") { error("Disabled source was read") }
        assertTrue(plan.sources.isEmpty())
        assertFalse(plan.insufficient)
    }

    @Test fun splitKeepsEveryCharacter() {
        val text = "Łódź🌍żółć".repeat(200)
        val seen = StringBuilder()
        val result = prepareLongPrompt(arrayOf("user"), arrayOf(text.encodeToByteArray()), 256,
            { _, data, budget ->
                val prompt = data.single().decodeToString(throwOnInvalidSequence = true)
                if (prompt.length > 420) throw IllegalArgumentException("GGUF_CONTEXT_FULL")
                if (budget == 128) seen.append(prompt.substringAfter("Fragment:\n"))
                7
            }, { "notatki" })
        assertEquals(7, result)
        assertEquals(text, seen.toString())
    }

    @Test fun historyFirst() {
        var count = 0
        prepareLongPrompt(arrayOf("user", "assistant", "user"),
            arrayOf("a", "b", "pytanie").map { it.encodeToByteArray() }.toTypedArray(), 256,
            { roles, data, budget ->
                if (roles.size > 1) throw IllegalArgumentException("GGUF_CONTEXT_FULL")
                if (budget == 256) assertTrue(data.single().decodeToString().endsWith("pytanie"))
                5
            }, { count++; "historia" })
        assertEquals(1, count)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidInputIsNeverSummarized() {
        prepareLongPrompt(arrayOf("user"), arrayOf(byteArrayOf(1)), 256,
            { _, _, _ -> throw IllegalArgumentException("Invalid input") }, { error("unexpected") })
    }
}
