// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.domain.*

class LlamaGenerationCheckTest {
    private val model = LlmModelId("synthetic")
    private class Fixture(private val events: (String) -> List<LlmEvent>,
        location: LlmExecutionLocation = LlmExecutionLocation.LOCAL,
        private val cleanup: suspend () -> Unit = {}) : LlmProvider {
        override val providerId = "fixture"
        override val capabilities = LlmProviderCapabilities(location, true, false, 512)
        var calls = 0
        var releases = 0
        override fun generate(request: LlmRequest): Flow<LlmEvent> = flow {
            calls++
            assertEquals(LlmExecutionMode.LOCAL_ONLY, request.executionMode)
            assertEquals(16, request.maxOutputTokens)
            assertEquals(0f, request.temperature, 0f)
            assertEquals(1, request.messages.size)
            assertEquals(LlmMessageRole.USER, request.messages.single().role)
            events(request.requestId).forEach { emit(it) }
        }
        override suspend fun cancel(requestId: String) = Unit
        override suspend fun release() { releases++; cleanup() }
    }

    @Test fun requiresNonblankTextAndCompletedLocalStream() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        assertEquals(LlamaGenerationCheckResult.GENERATED_TEXT, LlamaGenerationCheck.check(p, model))
        assertEquals(1, p.calls)
        assertEquals(1, p.releases)
    }

    @Test fun emptyResponseIsNotSuccessfulInference() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.Usage(id, 12, 0),
            LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        assertEquals(LlamaGenerationCheckResult.NO_RESULT, LlamaGenerationCheck.check(p, model))
        assertEquals(1, p.releases)
    }

    @Test fun mismatchedIdsAndIncompleteStreamsFail() = runBlocking {
        for (events in listOf<(String) -> List<LlmEvent>>(
            { id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta("different", "OK")) },
            { id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK")) },
            { id -> listOf(LlmEvent.Started(id), LlmEvent.Usage(id, 12, 17)) }
        )) {
            val p = Fixture(events)
            assertEquals(LlamaGenerationCheckResult.FAILED, LlamaGenerationCheck.check(p, model))
            assertEquals(1, p.releases)
        }
    }

    @Test fun refusesRemoteProviderBeforeGeneration() = runBlocking {
        val p = Fixture({ error("No request expected") }, LlmExecutionLocation.REMOTE)
        assertEquals(LlamaGenerationCheckResult.FAILED, LlamaGenerationCheck.check(p, model))
        assertEquals(0, p.calls)
        assertEquals(1, p.releases)
    }

    @Test fun cancellationDuringReleaseDoesNotPublishSuccess() = runBlocking {
        val cleaning = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) },
            cleanup = { cleaning.complete(Unit); finish.await() })
        var returned = false
        val job = launch {
            LlamaGenerationCheck.check(p, model)
            returned = true
        }
        cleaning.await()
        job.cancel()
        finish.complete(Unit)
        job.join()
        assertFalse(returned)
        assertEquals(1, p.releases)
    }
    @Test fun rejectsMalformedCompletedDiagnosticText() = runBlocking {
        for (invalid in listOf("a\u0000b", "\uD800", "\uDC00")) {
            val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, invalid),
                LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
            assertEquals(LlamaGenerationCheckResult.FAILED, LlamaGenerationCheck.check(p, model))
            assertEquals(1, p.releases)
        }
    }

    @Test fun acceptsUnicodePairSplitAcrossDeltas() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "\uD83D"),
            LlmEvent.TextDelta(id, "\uDE00"), LlmEvent.Usage(id, 12, 1),
            LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        assertEquals(LlamaGenerationCheckResult.GENERATED_TEXT, LlamaGenerationCheck.check(p, model))
        assertEquals(1, p.releases)
    }

    @Test fun inputTokenBudgetMustReserveOutputCapacity() = runBlocking {
        for (input in listOf(0, 496, 497)) {
            val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
                LlmEvent.Usage(id, input, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
            val expected = if (input == 496) LlamaGenerationCheckResult.GENERATED_TEXT
                else LlamaGenerationCheckResult.FAILED
            assertEquals(expected, LlamaGenerationCheck.check(p, model))
            assertEquals(1, p.releases)
        }
    }
}
