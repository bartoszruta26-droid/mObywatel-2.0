// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ReplyContinuationTest {
    @Test fun resumesOnlyAfterLengthAndStopsAfterCompletion() = runBlocking {
        var calls = 0
        var totals: LocalReplyMetrics? = null
        val previews = mutableListOf<String>()
        val answer = ReplyContinuation.run("Pytanie", emptyList(), LocalReplyProfile.STANDARD,
            8, false, { previews.add(it) }, { totals = it }) { prompt, history, _, record ->
            calls++
            if (calls == 1) {
                assertEquals("Pytanie", prompt)
                assertTrue(history.isEmpty())
            } else {
                assertTrue(prompt.startsWith("Dokończ"))
                assertEquals(2, history.size)
            }
            record(LocalReplyMetrics(10, 4, 20, endedByLimit = calls < 3))
            listOf("Pierwsze zdanie.", "Drugie zdanie.", "Drugie zdanie. Trzecie.")[calls - 1]
        }
        assertEquals("Pierwsze zdanie. Drugie zdanie. Trzecie.", answer)
        assertEquals(3, calls)
        assertEquals(12, totals?.outputTokens)
        assertEquals(false, totals?.endedByLimit)
        assertEquals(answer, previews.last())
    }

    @Test fun respectsSettingAndDoesNotResumeNormalStop() = runBlocking {
        for (limit in listOf(0, 1, 2, 8, 999)) {
            var calls = 0
            ReplyContinuation.run("Prompt", emptyList(), LocalReplyProfile.SHORT,
                limit, true, {}, {}) { input, _, _, record ->
                if (calls > 0) assertTrue(input.startsWith("Continue"))
                record(LocalReplyMetrics(5, 2, 10, endedByLimit = true))
                "Part ${++calls}."
            }
            assertEquals(1 + minOf(8, limit), calls)
        }
        var normal = 0
        ReplyContinuation.run("Prompt", emptyList(), LocalReplyProfile.SHORT,
            8, false, {}, {}) { _, _, _, record ->
            normal++
            record(LocalReplyMetrics(1, 1, 1))
            "Done."
        }
        assertEquals(1, normal)
    }

    @Test fun duplicateOrFailurePreservesFirstAnswer() = runBlocking {
        for (repeat in listOf("  TEKST   odpowiedzi. ", null, "")) {
            var calls = 0
            val result = ReplyContinuation.run("Pytanie", emptyList(), LocalReplyProfile.STANDARD,
                8, false, {}, {}) { _, _, _, record ->
                record(LocalReplyMetrics(10, 8, 12, endedByLimit = true))
                if (++calls == 1) "Tekst odpowiedzi." else repeat
            }
            assertEquals(2, calls)
            assertEquals("Tekst odpowiedzi.", result)
        }
        val text = "a b c d e f g h i j k l m n o p q r s t u v w x"
        assertNull(ReplyContinuation.append(text, "z " + text.drop(2)))
        assertEquals("Wstęp i zakończenie.", ReplyContinuation.append("Wstęp i zakończe", "i zakończenie."))
    }

    @Test fun cancellationPropagates() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                ReplyContinuation.run("Q", emptyList(), LocalReplyProfile.STANDARD,
                    2, false, {}, {}) { _, _, _, _ -> throw CancellationException() }
            }
        }
    }
}
