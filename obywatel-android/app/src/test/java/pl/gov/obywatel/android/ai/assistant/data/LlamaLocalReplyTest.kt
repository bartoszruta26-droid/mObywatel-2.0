// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import org.junit.Assert.*
import pl.gov.obywatel.android.DiagnosticBuffer
import pl.gov.obywatel.android.AssistantHistoryMessage
import pl.gov.obywatel.android.DiagnosticLevel
import pl.gov.obywatel.android.DiagnosticOutcome
import pl.gov.obywatel.android.DiagnosticStage
import kotlinx.coroutines.CancellationException
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.domain.*

class LlamaLocalReplyTest {
    private val model = LlmModelId("synthetic")
    private class Fixture(private val events: (String) -> List<LlmEvent>,
        location: LlmExecutionLocation = LlmExecutionLocation.LOCAL,
        private val expectedHistory: List<LlmMessage> = emptyList(),
        private val expectedOutput: Int = 128,
        contextLimit: Int = 2048,
        private val cleanup: suspend () -> Unit = {}) : LlmProvider {
        override val providerId = "fixture"
        override val capabilities = LlmProviderCapabilities(location, true, false, contextLimit)
        var calls = 0
        var releases = 0
        override fun generate(request: LlmRequest): Flow<LlmEvent> = flow {
            calls++
            assertEquals(LlmExecutionMode.LOCAL_ONLY, request.executionMode)
            assertEquals(expectedOutput, request.maxOutputTokens)
            assertEquals(expectedHistory, request.messages.dropLast(1))
            assertEquals(expectedHistory.size + 1, request.messages.size)
            assertEquals("Fixture question", (request.messages.last().content.single() as LlmContentPart.PlainText).text)
            events(request.requestId).forEach { emit(it) }
        }
        override suspend fun cancel(requestId: String) = Unit
        override suspend fun release() { releases++; cleanup() }
    }

    @Test fun selectedOutputIsBoundedByContext() {
        assertEquals(16384, LlamaLocalReply.outputBudget(LocalReplyProfile.BOOK, true, 16384))
        assertEquals(4095, LlamaLocalReply.outputBudget(LocalReplyProfile.MAIL, true, 8192))
        assertEquals(512, LlamaLocalReply.outputBudget(LocalReplyProfile.MAIL, false, 8192))
        assertEquals(2048, LlamaLocalReply.outputBudget(LocalReplyProfile.MAIL, true, -7))
        for (limit in LlamaLocalReply.outputChoices) {
            assertEquals(limit, LlamaLocalReply.outputBudget(LocalReplyProfile.BOOK, true, limit))
        }
    }

    @Test fun longGenerationReservesRoomForActualPrompt() = runBlocking {
        assertEquals(128, LlamaLocalReply.outputBudget(LocalReplyProfile.STANDARD, false))
        assertEquals(1024, LlamaLocalReply.outputBudget(LocalReplyProfile.STANDARD, true))
        assertEquals(5120, LlamaLocalReply.outputBudget(LocalReplyProfile.MAXIMUM, true))
        assertEquals(1144000L, LlamaLocalReply.deadlineMs(LocalReplyProfile.MAIL, true))
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Result"),
            LlmEvent.Usage(id, 3000, 1096), LlmEvent.Completed(id, LlmFinishReason.LENGTH)) },
            expectedOutput = 2048, contextLimit = 4096)
        assertEquals("Result", LlamaLocalReply.generate(p, model, "Fixture question",
            profile = LocalReplyProfile.MAIL, longReply = true))
        assertEquals(1, p.releases)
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

    private fun message(role: LlmMessageRole, text: String) =
        LlmMessage(role, listOf(LlmContentPart.PlainText(text)))

    private fun pair(question: String, answer: String) =
        listOf(message(LlmMessageRole.USER, question), message(LlmMessageRole.ASSISTANT, answer))

    @Test fun keepsOnlyTwoNewestCompletePairsInOrder() {
        val old = pair("old question", "old reply")
        val middle = pair("middle question", "middle reply")
        val newest = pair("newest question", "newest reply")
        assertEquals(middle + newest, LlamaLocalReply.boundedHistory(old + middle + newest))
    }

    @Test fun historyLimitNeverTruncatesOrSkipsAnOverBudgetPair() {
        val full = pair("x".repeat(500), "y".repeat(500))
        val older = pair("old", "answer")
        assertEquals(full, LlamaLocalReply.boundedHistory(older + full))
        assertTrue(LlamaLocalReply.boundedHistory(older + pair("x".repeat(500), "y".repeat(501))).isEmpty())
    }

    @Test fun malformedRoleOrderDoesNotBecomePromptContext() {
        assertTrue(LlamaLocalReply.boundedHistory(listOf(message(LlmMessageRole.ASSISTANT, "orphan"),
            message(LlmMessageRole.USER, "unfinished"))).isEmpty())
    }

    @Test fun sendsOnlyRetainedHistoryAndCurrentQuestionLocally() = runBlocking {
        val history = pair("old", "reply") + pair("recent", "answer") + pair("new", "result")
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) },
            expectedHistory = history.takeLast(4))
        assertEquals("OK", LlamaLocalReply.generate(p, model, "Fixture question", history))
        assertEquals(1, p.releases)
    }

    @Test fun diagnosticsCorrelateStartAndCompletionWithoutConversationText() = runBlocking {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Private fixture reply"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        assertEquals("Private fixture reply", LlamaLocalReply.generate(p, model, "Fixture question", diagnosticLog = log))
        val events = log.state.value.events
        assertEquals(listOf(DiagnosticLevel.VERBOSE, DiagnosticLevel.DEBUG), events.map { it.level })
        assertEquals(listOf(DiagnosticOutcome.START, DiagnosticOutcome.OK), events.map { it.outcome })
        assertTrue(events.all { it.stage == DiagnosticStage.AI_GENERATION })
        assertNotNull(events.first().operationId)
        assertEquals(events.first().operationId, events.last().operationId)
        assertEquals(listOf(events.last()), log.state.value.notificationEvents)
        assertFalse(log.report().contains("Fixture question"))
        assertFalse(log.report().contains("Private fixture reply"))
    }

    @Test fun incompleteReplyRecordsErrorInNotificationBuffer() = runBlocking {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.ERROR) }
        val p = Fixture({ id -> listOf(LlmEvent.Started(id)) })
        assertNull(LlamaLocalReply.generate(p, model, "Fixture question", diagnosticLog = log))
        val event = log.state.value.events.single()
        assertEquals(DiagnosticLevel.ERROR, event.level)
        assertEquals(DiagnosticOutcome.ERROR, event.outcome)
        assertEquals(listOf(event), log.state.value.notificationEvents)
    }

    @Test fun cancellationReleasesProviderAndRecordsDebugNotError() = runBlocking {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val p = Fixture({ throw CancellationException("Synthetic cancellation") })
        try {
            LlamaLocalReply.generate(p, model, "Fixture question", diagnosticLog = log)
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertEquals(1, p.releases)
            assertEquals(DiagnosticOutcome.CANCELLED, log.state.value.events.last().outcome)
            assertEquals(DiagnosticLevel.DEBUG, log.state.value.events.last().level)
            assertFalse(log.report().contains("Synthetic cancellation"))
        }
        Unit
    }

    @Test fun provisionalPreviewFollowsValidatedTextAndDoesNotReplaceCompletion() = runBlocking {
        val previews = mutableListOf<String>()
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Test"),
            LlmEvent.TextDelta(id, " reply"), LlmEvent.Usage(id, 12, 2),
            LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        assertEquals("Test reply", LlamaLocalReply.generate(p, model, "Fixture question",
            onPreview = { previews.add(it) }))
        assertEquals(listOf("Test", "Test reply"), previews)
        assertEquals(1, p.releases)
    }

    @Test fun incompletePreviewIsNeverReturnedAsFinalReply() = runBlocking {
        val previews = mutableListOf<String>()
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Partial"),
            LlmEvent.TextDelta("different", "Rejected")) })
        assertNull(LlamaLocalReply.generate(p, model, "Fixture question", onPreview = { previews.add(it) }))
        assertEquals(listOf("Partial"), previews)
        assertEquals(1, p.releases)
    }

    @Test fun metricsArePublishedOnlyAfterSuccessfulCompletionAndRelease() = runBlocking {
        val observations = mutableListOf<LocalReplyMetrics>()
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        assertEquals("OK", LlamaLocalReply.generate(p, model, "Fixture question",
            onMetrics = { assertEquals(1, p.releases); observations.add(it) }))
        val metrics = observations.single()
        assertEquals(12, metrics.inputTokens)
        assertEquals(1, metrics.outputTokens)
        assertTrue(metrics.elapsedMillis >= 0)
        assertNotNull(metrics.firstTextMillis)
        assertTrue(requireNotNull(metrics.firstTextMillis) in 0L..metrics.elapsedMillis)
    }

    @Test fun failedOrCancelledGenerationDoesNotPublishMetrics() = runBlocking {
        val observations = mutableListOf<LocalReplyMetrics>()
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Partial"),
            LlmEvent.Usage(id, 12, 1)) })
        assertNull(LlamaLocalReply.generate(p, model, "Fixture question", onMetrics = { observations.add(it) }))
        val cancelled = Fixture({ throw CancellationException("Synthetic cancellation") })
        try {
            LlamaLocalReply.generate(cancelled, model, "Fixture question", onMetrics = { observations.add(it) })
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertEquals(1, cancelled.releases)
        }
        assertTrue(observations.isEmpty())
    }

    @Test fun heapSamplesBracketGenerationAndRelease() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        val samples = listOf(LocalReplyMemory(100, 200), LocalReplyMemory(120, 180))
        var sampleCount = 0
        val observed = mutableListOf<LocalReplyMetrics>()
        assertEquals("OK", LlamaLocalReply.generate(p, model, "Fixture question",
            onMetrics = { observed.add(it) }, memorySampler = {
                assertEquals(sampleCount, p.releases)
                samples[sampleCount++]
            }))
        assertEquals(2, sampleCount)
        assertEquals(samples[0], observed.single().memoryBefore)
        assertEquals(samples[1], observed.single().memoryAfterRelease)
    }

    @Test fun unavailableHeapSampleDoesNotInvalidateSuccessfulReply() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        val observed = mutableListOf<LocalReplyMetrics>()
        assertEquals("OK", LlamaLocalReply.generate(p, model, "Fixture question",
            onMetrics = { observed.add(it) }, memorySampler = { error("Unavailable") }))
        assertNull(observed.single().memoryBefore)
        assertNull(observed.single().memoryAfterRelease)
    }

    @Test fun selectedProfilesSetAndEnforceOutputBudget() = runBlocking {
        for (profile in LocalReplyProfile.entries) {
            val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
                LlmEvent.Usage(id, 12, profile.outputTokens), LlmEvent.Completed(id, LlmFinishReason.LENGTH)) },
                expectedOutput = profile.outputTokens, contextLimit = profile.contextTokens)
            assertEquals("OK", LlamaLocalReply.generate(p, model, "Fixture question", profile = profile))
            assertEquals(1, p.releases)
            val oversized = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Partial"),
                LlmEvent.Usage(id, 12, profile.outputTokens + 1), LlmEvent.Completed(id, LlmFinishReason.LENGTH)) },
                expectedOutput = profile.outputTokens, contextLimit = profile.contextTokens)
            assertNull(LlamaLocalReply.generate(oversized, model, "Fixture question", profile = profile))
            assertEquals(1, oversized.releases)
        }
    }

    @Test fun insufficientContextIsRejectedBeforeCallingProvider() = runBlocking {
        val p = Fixture({ error("No request expected") }, contextLimit = 1024)
        assertNull(LlamaLocalReply.generate(p, model, "Fixture question", profile = LocalReplyProfile.EXTENDED))
        assertEquals(0, p.calls)
        assertEquals(1, p.releases)
    }

    @Test fun providerFailuresRetainRedactedDiagnosticCategory() = runBlocking {
        for ((code, category) in listOf(
            LlmFailureCode.INVALID_REQUEST to pl.gov.obywatel.android.DiagnosticError.CONFIGURATION,
            LlmFailureCode.PERMISSION_REQUIRED to pl.gov.obywatel.android.DiagnosticError.PERMISSION,
            LlmFailureCode.MODEL_UNAVAILABLE to pl.gov.obywatel.android.DiagnosticError.SERVICE_UNAVAILABLE,
            LlmFailureCode.RUNTIME_FAILURE to pl.gov.obywatel.android.DiagnosticError.OTHER
        )) {
            val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
            val p = Fixture({ id -> listOf(LlmEvent.Failed(id, LlmFailure(code, false))) })
            assertNull(LlamaLocalReply.generate(p, model, "Fixture question", diagnosticLog = log))
            assertEquals(category, log.state.value.events.last().error)
            assertEquals(1, p.releases)
        }
    }

    @Test fun providerCancellationIsNotLoggedAsRuntimeFailure() = runBlocking {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val p = Fixture({ id -> listOf(LlmEvent.Failed(id, LlmFailure(LlmFailureCode.CANCELLED, false))) })
        assertNull(LlamaLocalReply.generate(p, model, "Fixture question", diagnosticLog = log))
        assertEquals(DiagnosticOutcome.CANCELLED, log.state.value.events.last().outcome)
        assertEquals(DiagnosticLevel.DEBUG, log.state.value.events.last().level)
        assertEquals(1, p.releases)
    }

    @Test fun usageBeyondInputBudgetIsNotAcceptedAsCompletedReply() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Partial"),
            LlmEvent.Usage(id, 1921, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        assertNull(LlamaLocalReply.generate(p, model, "Fixture question"))
        assertEquals(1, p.releases)
    }

    @Test fun cancellationDuringReleaseDoesNotPublishSuccess() = runBlocking {
        val cleaning = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) },
            cleanup = { cleaning.complete(Unit); finish.await() })
        var returned = false
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        var publishedMetrics = false
        val job = launch {
            LlamaLocalReply.generate(p, model, "Fixture question", diagnosticLog = log,
                onMetrics = { publishedMetrics = true })
            returned = true
        }
        cleaning.await()
        job.cancel()
        finish.complete(Unit)
        job.join()
        assertFalse(returned)
        assertEquals(1, p.releases)
        assertFalse(publishedMetrics)
        assertEquals(DiagnosticOutcome.CANCELLED, log.state.value.events.last().outcome)
    }

    @Test fun storedHistoryDoesNotJoinMessagesAcrossBlankEntry() {
        val history = listOf(AssistantHistoryMessage(true, "Old question"),
            AssistantHistoryMessage(false, " "), AssistantHistoryMessage(false, "Orphan"))
        assertTrue(LlamaLocalReply.boundedStoredHistory(history).isEmpty())
    }

    @Test fun storedHistoryRetainsCompleteRecentPairAfterInvalidEntry() {
        val history = listOf(AssistantHistoryMessage(true, "Old question"),
            AssistantHistoryMessage(false, ""), AssistantHistoryMessage(true, "New question"),
            AssistantHistoryMessage(false, "New reply"))
        assertEquals(pair("New question", "New reply"), LlamaLocalReply.boundedStoredHistory(history))
    }

    @Test fun storedHistoryRespectsSizeAndRoleLimits() {
        assertTrue(LlamaLocalReply.boundedStoredHistory(listOf(
            AssistantHistoryMessage(true, "x".repeat(501)),
            AssistantHistoryMessage(false, "y".repeat(500)))).isEmpty())
        assertTrue(LlamaLocalReply.boundedStoredHistory(listOf(
            AssistantHistoryMessage(false, "Orphan"),
            AssistantHistoryMessage(false, "Reply"))).isEmpty())
    }

    @Test fun invalidQuestionsAreRejectedBeforeProviderGeneration() = runBlocking {
        for (question in listOf("a\u0000b", "\uD800", "\uDC00", "\uD800x")) {
            val p = Fixture({ error("No request expected") })
            val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
            assertNull(LlamaLocalReply.generate(p, model, question, diagnosticLog = log))
            assertEquals(0, p.calls)
            assertEquals(1, p.releases)
            assertEquals(pl.gov.obywatel.android.DiagnosticError.CONFIGURATION, log.state.value.events.last().error)
        }
    }

    @Test fun malformedStoredTextDoesNotJoinTurnsAcrossInvalidEntry() {
        val history = listOf(AssistantHistoryMessage(true, "Old question"),
            AssistantHistoryMessage(false, "\uD800"), AssistantHistoryMessage(false, "Orphan"))
        assertTrue(LlamaLocalReply.boundedStoredHistory(history).isEmpty())
    }

    @Test fun completeUnicodeTurnsArePreserved() {
        val question = "Zażółć gęślą jaźń \uD83D\uDE00"
        val answer = "Odpowiedź"
        assertEquals(pair(question, answer), LlamaLocalReply.boundedStoredHistory(
            listOf(AssistantHistoryMessage(true, question), AssistantHistoryMessage(false, answer))))
    }

    @Test fun successfulMetricsDistinguishStopFromLengthLimit() = runBlocking {
        for (reason in listOf(LlmFinishReason.STOP, LlmFinishReason.LENGTH)) {
            val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "OK"),
                LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, reason)) })
            val observed = mutableListOf<LocalReplyMetrics>()
            assertEquals("OK", LlamaLocalReply.generate(p, model, "Fixture question",
                onMetrics = { observed.add(it) }))
            assertEquals(reason == LlmFinishReason.LENGTH, observed.single().endedByLimit)
            assertEquals(1, p.releases)
        }
    }

    @Test fun nonTextCompletionNeverPublishesLengthMetadata() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, "Partial"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.TOOL_PROPOSAL)) })
        val observed = mutableListOf<LocalReplyMetrics>()
        assertNull(LlamaLocalReply.generate(p, model, "Fixture question", onMetrics = { observed.add(it) }))
        assertTrue(observed.isEmpty())
        assertEquals(1, p.releases)
    }
    @Test fun malformedCompletedTextIsNotReturnedOrMeasured() = runBlocking {
        for (invalid in listOf("a\u0000b", "\uD800", "\uDC00")) {
            val p = Fixture({ id -> listOf(LlmEvent.Started(id), LlmEvent.TextDelta(id, invalid),
                LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
            val observed = mutableListOf<LocalReplyMetrics>()
            assertNull(LlamaLocalReply.generate(p, model, "Fixture question",
                onMetrics = { observed.add(it) }))
            assertTrue(observed.isEmpty())
            assertEquals(1, p.releases)
        }
    }
    @Test fun splitSurrogatePairIsNotPublishedUntilComplete() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id),
            LlmEvent.TextDelta(id, "\uD83D"), LlmEvent.TextDelta(id, "\uDE00"),
            LlmEvent.Usage(id, 12, 1), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        val previews = mutableListOf<String>()
        assertEquals("\uD83D\uDE00", LlamaLocalReply.generate(p, model, "Fixture question",
            onPreview = { previews.add(it) }))
        assertEquals(listOf("\uD83D\uDE00"), previews)
        assertEquals(1, p.releases)
    }

    @Test fun malformedPreviewIsNeverPublished() = runBlocking {
        for (invalid in listOf("x\u0000y", "\uDC00", "\uD800x")) {
            val p = Fixture({ id -> listOf(LlmEvent.Started(id),
                LlmEvent.TextDelta(id, invalid), LlmEvent.Usage(id, 12, 1),
                LlmEvent.Completed(id, LlmFinishReason.STOP)) })
            val previews = mutableListOf<String>()
            assertNull(LlamaLocalReply.generate(p, model, "Fixture question",
                onPreview = { previews.add(it) }))
            assertTrue(previews.isEmpty())
            assertEquals(1, p.releases)
        }
    }
    @Test fun unchangedPreviewIsNotPublishedAgain() = runBlocking {
        val p = Fixture({ id -> listOf(LlmEvent.Started(id),
            LlmEvent.TextDelta(id, "OK"),
            LlmEvent.TextDelta(id, "\uD83D"), LlmEvent.TextDelta(id, "\uDE00"),
            LlmEvent.Usage(id, 12, 2), LlmEvent.Completed(id, LlmFinishReason.STOP)) })
        val previews = mutableListOf<String>()
        val metrics = mutableListOf<LocalReplyMetrics>()
        assertEquals("OK\uD83D\uDE00", LlamaLocalReply.generate(p, model, "Fixture question",
            onPreview = { previews.add(it) }, onMetrics = { metrics.add(it) }))
        assertEquals(listOf("OK", "OK\uD83D\uDE00"), previews)
        assertTrue(requireNotNull(metrics.single().firstTextMillis) in 0L..metrics.single().elapsedMillis)
    }

    @Test fun firstTextTimingMustBeWithinObservedDuration() {
        for (invalid in listOf(-1L, 11L)) {
            assertThrows(IllegalArgumentException::class.java) {
                LocalReplyMetrics(1, 1, 10, firstTextMillis = invalid)
            }
        }
        assertNull(LocalReplyMetrics(1, 1, 10).firstTextMillis)
    }
    @Test fun overallReplyRateIncludesFullObservedDuration() {
        assertEquals(20.0, requireNotNull(LocalReplyMetrics(10, 40, 2000).observedReplyTokensPerSecond()), 0.0001)
        assertEquals(0.5, requireNotNull(LocalReplyMetrics(10, 1, 2000).observedReplyTokensPerSecond()), 0.0001)
        assertNull(LocalReplyMetrics(10, 1, 0).observedReplyTokensPerSecond())
        assertEquals(1000.0 * Int.MAX_VALUE,
            requireNotNull(LocalReplyMetrics(1, Int.MAX_VALUE, 1).observedReplyTokensPerSecond()), 0.0)
    }
}
