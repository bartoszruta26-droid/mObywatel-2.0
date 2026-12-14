// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.domain.*

class LlamaLocalReplyTest {
    private val model = LlmModelId("synthetic")
    private class Fixture(private val events: (String) -> List<LlmEvent>,
        location: LlmExecutionLocation = LlmExecutionLocation.LOCAL) : LlmProvider {
        override val providerId = "fixture"
        override val capabilities = LlmProviderCapabilities(location, true, false, 2048)
        var calls = 0
        var releases = 0
        override fun generate(request: LlmRequest): Flow<LlmEvent> = flow {
            calls++
            assertEquals(LlmExecutionMode.LOCAL_ONLY, request.executionMode)
            assertEquals(128, request.maxOutputTokens)
            assertEquals(1, request.messages.size)
            assertEquals("Fixture question", (request.messages.single().content.single() as LlmContentPart.PlainText).text)
            events(request.requestId).forEach { emit(it) }
        }
        override suspend fun cancel(requestId: String) = Unit
        override suspend fun release() { releases++ }
    }

    @Test fun returnsOnlyCompleteCorrelatedText() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Test"),
            LlmEvent.TextDelta(id, " reply"), LlmEvent.Usage(id, 12, 2),
            LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        assertEquals("Test reply", LlamaLocalReply.generate(p, model, "Fixture question"))
        assertEquals(1, p.releases)
    }

    @Test fun rejectsIncompleteMismatchedAndOversizedReplies() = runBlocking {
        for (events in listOf<(String) -> List<LlmEvent>>(
            { id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Partial")) },
            { id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta("different", "Other")) },
            { id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "x".repeat(4097))) },
            { id -> listOf(LlmEvent.Started(id), LlmEvent.Usage(id, 12, 0), LlmEvent.Completed(id, LlmFinishReason.STOP)) }
        )) {
            val p = Fixture(events)
            assertNull(LlamaLocalReply.generate(p, model, "Fixture question"))
            assertEquals(1, p.releases)
        }
    }

    @Test fun neverCallsRemoteProvider() = runBlocking {
        val p = Fixture({ error("No request expected") }, LlmExecutionLocation.REMOTE)
        assertNull(LlamaLocalReply.generate(p, model, "Fixture question"))
        assertEquals(0, p.calls)
        assertEquals(1, p.releases)
    }
}
