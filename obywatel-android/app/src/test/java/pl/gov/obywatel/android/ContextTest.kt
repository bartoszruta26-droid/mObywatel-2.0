// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.data.prepareLongPrompt

class ContextTest {
    @Test fun windowIsIndependentOfModel() {
        assertEquals(8192, ggufWindow(8192, 1024, 1024, true, false, 1))
        assertEquals(1024, ggufWindow(8192, 1024, 1024, false, false, 1))
        assertEquals(1024, ggufWindow(32768, 4096, 4096, true, true, null))
        assertEquals(1024, ggufWindow(32768, 4096, 4096, true, false, 3))
        assertEquals(2048, ggufWindow(-1, 2048, 4096, true, false, null))
        assertEquals(32768, ggufWindow(32768, 1024, 4096, true, false, 0))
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
