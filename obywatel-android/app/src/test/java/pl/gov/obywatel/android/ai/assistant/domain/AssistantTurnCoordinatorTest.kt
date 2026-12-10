// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantTurnCoordinatorTest {
    private class FakeProvider(
        private val responses: MutableList<List<LlmEvent>>,
        supportsTools: Boolean = true,
        location: LlmExecutionLocation = LlmExecutionLocation.LOCAL,
        private val failDuringGeneration: Boolean = false,
        private val failWithIllegalArgument: Boolean = false
    ) : LlmProvider {
        override val providerId = "fake"
        override val capabilities = LlmProviderCapabilities(
            executionLocation = location,
            supportsStreaming = true,
            supportsToolCallProposals = supportsTools,
            maxContextTokens = 4096
        )
        val requests = mutableListOf<LlmRequest>()
        var cancelCount = 0

        override fun generate(request: LlmRequest): Flow<LlmEvent> = flow {
            requests += request
            val response = responses.removeAt(0)
            response.forEach { emit(it) }
            if (failDuringGeneration) throw IllegalStateException("Provider stream failed")
            if (failWithIllegalArgument) throw IllegalArgumentException("Invalid provider stream")
        }

        override suspend fun cancel(requestId: String) {
            cancelCount++
        }

        override suspend fun release() = Unit
    }

    private class FakeTool(
        private val output: String = "Szkic przygotowany.",
        id: String = "document.prepare"
    ) : AssistantTool {
        override val descriptor = AssistantToolDescriptor(
            id = id,
            description = "Przygotuj szkic dokumentu",
            risk = AssistantToolRisk.PREPARE_LOCAL_CHANGE
        )
        var executions = 0

        override fun validateArguments(argumentsJson: String) =
            if (argumentsJson == """{"template":"basic"}""") {
                AssistantToolArgumentValidation.Valid()
            } else {
                AssistantToolArgumentValidation.Invalid(AssistantToolArgumentError.INVALID_VALUE)
            }

        override suspend fun execute(argumentsJson: String): AssistantToolResult {
            executions++
            return AssistantToolResult.Success(output)
        }
    }

    private fun request() = LlmRequest(
        requestId = "turn-1",
        modelId = LlmModelId("qwen-test"),
        messages = listOf(
            LlmMessage(LlmMessageRole.USER, listOf(LlmContentPart.PlainText("Przygotuj szkic.")))
        )
    )

    private fun policy(allowed: Set<String> = setOf("document.prepare")) =
        AssistantToolSessionPolicy("session-1", allowed, emptySet())

    private fun toolProposal(id: String = "call-1") = LlmToolCallProposal(
        callId = id,
        toolId = "document.prepare",
        argumentsJson = """{"template":"basic"}"""
    )

    private fun toolRound(requestId: String = "turn-1") = listOf(
        LlmEvent.Started(requestId),
        LlmEvent.TextDelta(requestId, "Przygotowuję."),
        LlmEvent.ToolCallProposed(requestId, toolProposal()),
        LlmEvent.Completed(requestId, LlmFinishReason.TOOL_PROPOSAL)
    )

    private fun finalRound(requestId: String = "turn-1") = listOf(
        LlmEvent.Started(requestId),
        LlmEvent.TextDelta(requestId, "Gotowe."),
        LlmEvent.Completed(requestId, LlmFinishReason.STOP)
    )

    private fun registry(vararg tools: FakeTool) =
        AssistantToolRegistry(
            tools.toList(),
            ToolConfirmationGateway { true },
            AssistantToolExecutionAuthorization { _, _, _, action ->
                AssistantToolExecutionAuthorizationResult.Executed(action())
            }
        )

    @Test
    fun localOnlyRequestNeverReachesRemoteProvider() = runBlocking {
        val provider = FakeProvider(mutableListOf(finalRound()), location = LlmExecutionLocation.REMOTE)
        val coordinator = AssistantTurnCoordinator(provider, registry(FakeTool()))
        val blocked = coordinator.run(request(), policy())
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.LOCAL_PROVIDER_REQUIRED), blocked)
        assertTrue(provider.requests.isEmpty())
        val allowed = coordinator.run(request().copy(executionMode = LlmExecutionMode.REMOTE_USER_APPROVED), policy())
        assertTrue(allowed is AssistantTurnResult.Completed)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun rejectsExcessTextBeforeNotifyingTheUi() = runBlocking {
        val full = "a".repeat(AssistantTurnCoordinator.MAX_TURN_TEXT_UTF16)
        val provider = FakeProvider(mutableListOf(listOf(
            LlmEvent.Started("turn-1"),
            LlmEvent.TextDelta("turn-1", full), LlmEvent.TextDelta("turn-1", "x")
        )))
        var delivered = 0
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy()) {
            if (it is AssistantTurnEvent.TextDelta) delivered += it.text.length
        }
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.CONTEXT_LIMIT_REACHED), result)
        assertEquals(full.length, delivered)
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun stopsProposalStreamAtLimitWithoutDispatchingPartialRound() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(listOf(
            LlmEvent.Started("turn-1"),
            LlmEvent.ToolCallProposed("turn-1", toolProposal("one")),
            LlmEvent.ToolCallProposed("turn-1", toolProposal("two"))
        )))
        val coordinator = AssistantTurnCoordinator(provider, registry(tool), maxToolCallsPerTurn = 1)
        var delivered = 0
        val result = coordinator.run(request(), policy()) { if (it is AssistantTurnEvent.ToolProposed) delivered++ }
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.TOOL_CALL_LIMIT_REACHED), result)
        assertEquals(1, delivered)
        assertEquals(0, tool.executions)
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun executesOnlyThroughRegistryAndFeedsTypedToolOutputIntoNextRound() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(toolRound(), finalRound()))
        val coordinator = AssistantTurnCoordinator(provider, registry(tool))

        val result = coordinator.run(request(), policy())

        assertTrue(result is AssistantTurnResult.Completed)
        assertEquals("Przygotowuję.Gotowe.", (result as AssistantTurnResult.Completed).text)
        assertEquals(1, tool.executions)
        assertEquals(2, provider.requests.size)
        assertEquals(request().messages, provider.requests.first().messages)
        val assistantMessage = provider.requests[1].messages.first { it.role == LlmMessageRole.ASSISTANT }
        assertTrue(assistantMessage.content.any { it is LlmContentPart.ToolCallRequest })
        val toolMessage = provider.requests[1].messages.first { it.role == LlmMessageRole.TOOL }
        assertTrue(toolMessage.content.single() is LlmContentPart.UntrustedToolOutput)
    }

    @Test
    fun unexpectedEventConsumerFailureCancelsActiveProvider() = runBlocking {
        val provider = FakeProvider(mutableListOf(finalRound()))
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy()) { event ->
            if (event is AssistantTurnEvent.TextDelta) throw IllegalStateException("UI listener failed")
        }
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_FAILURE), result)
        assertEquals(1, provider.cancelCount)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun unexpectedProviderStreamFailureCancelsActiveGeneration() = runBlocking {
        val provider = FakeProvider(
            mutableListOf(listOf(LlmEvent.Started("turn-1"))),
            failDuringGeneration = true
        )
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy())
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_FAILURE), result)
        assertEquals(1, provider.cancelCount)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun illegalArgumentFromUiCallbackCancelsProviderAndIsNotReportedAsContextLimit() = runBlocking {
        val provider = FakeProvider(mutableListOf(finalRound()))
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy()) { event ->
            if (event is AssistantTurnEvent.TextDelta) {
                throw IllegalArgumentException("Text renderer rejected an incoming fragment")
            }
        }
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_FAILURE), result)
        assertEquals(1, provider.cancelCount)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun illegalArgumentRaisedByProviderFlowCancelsActiveGeneration() = runBlocking {
        val provider = FakeProvider(
            mutableListOf(listOf(LlmEvent.Started("turn-1"), LlmEvent.TextDelta("turn-1", "Część"))),
            failWithIllegalArgument = true
        )
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy())
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_FAILURE), result)
        assertEquals(1, provider.cancelCount)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun completedTurnDoesNotCancelHealthyProvider() = runBlocking {
        val provider = FakeProvider(mutableListOf(finalRound()))
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy())
        assertTrue(result is AssistantTurnResult.Completed)
        assertEquals(0, provider.cancelCount)
    }

    @Test
    fun lengthLimitedAnswerReturnsFailureInsteadOfCompletedText() = runBlocking {
        val provider = FakeProvider(mutableListOf(listOf(
            LlmEvent.Started("turn-1"),
            LlmEvent.TextDelta("turn-1", "Ucięta odpowiedź"),
            LlmEvent.Completed("turn-1", LlmFinishReason.LENGTH)
        )))
        val tool = FakeTool()
        val deltas = mutableListOf<String>()
        val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy()) { event ->
            if (event is AssistantTurnEvent.TextDelta) deltas += event.text
        }
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.OUTPUT_TRUNCATED), result)
        assertEquals(listOf("Ucięta odpowiedź"), deltas)
        assertEquals(0, tool.executions)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun lengthLimitedToolProposalCannotExecuteOrStartAnotherRound() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(listOf(
            LlmEvent.Started("turn-1"),
            LlmEvent.ToolCallProposed("turn-1", toolProposal()),
            LlmEvent.Completed("turn-1", LlmFinishReason.LENGTH)
        )))
        val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy())
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.OUTPUT_TRUNCATED), result)
        assertEquals(0, tool.executions)
        assertEquals(1, provider.requests.size)
    }

    @Test
    fun lengthLimitedResponseAfterToolRoundIsNotReportedAsSuccess() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(
            toolRound(),
            listOf(
                LlmEvent.Started("turn-1"),
                LlmEvent.TextDelta("turn-1", "Niedokończona odpowiedź"),
                LlmEvent.Completed("turn-1", LlmFinishReason.LENGTH)
            )
        ))
        val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy())
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.OUTPUT_TRUNCATED), result)
        assertEquals(1, tool.executions)
        assertEquals(2, provider.requests.size)
    }

    @Test
    fun accountsForOneAssistantMessageAndOneResultPerToolBeforeDispatch() = runBlocking {
        for (freeSlots in listOf(2, 1)) {
            val tool = FakeTool()
            val provider = FakeProvider(mutableListOf(toolRound(), finalRound()))
            val coordinator = AssistantTurnCoordinator(provider, registry(tool))
            val seed = request()
            val filled = seed.copy(messages = List(LlmRequest.MAX_MESSAGES - freeSlots) { seed.messages.single() })
            val result = coordinator.run(filled, policy())
            if (freeSlots == 2) {
                assertTrue(result is AssistantTurnResult.Completed)
                assertEquals(1, tool.executions)
                assertEquals(LlmRequest.MAX_MESSAGES, provider.requests.last().messages.size)
            } else {
                assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.CONTEXT_LIMIT_REACHED), result)
                assertEquals(0, tool.executions)
                assertEquals(1, provider.requests.size)
            }
        }
    }

    @Test
    fun successfulToolWithEmptyOutputCompletesWithoutRepeatingTheAction() = runBlocking {
        val tool = FakeTool(output = "")
        val provider = FakeProvider(mutableListOf(toolRound(), finalRound()))
        val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy())
        assertTrue(result is AssistantTurnResult.Completed)
        assertEquals(1, tool.executions)
        val message = provider.requests.last().messages.last()
        assertEquals(LlmMessageRole.TOOL, message.role)
        assertEquals("Narzędzie zakończyło działanie bez treści wyniku.",
            (message.content.single() as LlmContentPart.UntrustedToolOutput).text)
    }

    @Test
    fun rejectedToolProposalIsReturnedToModelAsUntrustedToolOutput() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(toolRound(), finalRound()))
        val coordinator = AssistantTurnCoordinator(provider, registry(tool))

        val result = coordinator.run(request(), policy(allowed = emptySet()))

        assertTrue(result is AssistantTurnResult.Completed)
        assertEquals(0, tool.executions)
        val toolOutput = provider.requests[1].messages.first { it.role == LlmMessageRole.TOOL }
            .content.single() as LlmContentPart.UntrustedToolOutput
        assertTrue(toolOutput.text.contains("NOT_ALLOWLISTED"))
    }

    @Test
    fun refusesToolProposalsWhenProviderDoesNotAdvertiseSupport() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(toolRound()), supportsTools = false)
        val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy())

        assertEquals(
            AssistantTurnResult.Failed(AssistantTurnFailure.TOOL_PROPOSALS_NOT_SUPPORTED),
            result
        )
        assertEquals(0, tool.executions)
    }

    @Test
    fun enforcesToolRoundLimitBeforeDispatchingAnotherTool() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(toolRound()))
        val result = AssistantTurnCoordinator(
            provider,
            registry(tool),
            maxToolRounds = 0
        ).run(request(), policy())

        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.TOOL_ROUND_LIMIT_REACHED), result)
        assertEquals(0, tool.executions)
    }

    @Test
    fun rejectsMismatchedRequestIdAsProviderProtocolError() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(finalRound("other-request")))
        val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy())

        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR), result)
        assertEquals(1, provider.cancelCount)
        assertEquals(0, tool.executions)
    }

    @Test
    fun rejectsLateLifecycleEventsBeforeDispatchingPendingTools() = runBlocking {
        for (late in listOf(LlmEvent.Started("turn-1"), LlmEvent.Usage("turn-1", 1, 1))) {
            val tool = FakeTool()
            val provider = FakeProvider(mutableListOf(toolRound() + late))
            val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy())
            assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR), result)
            assertEquals(0, tool.executions)
            assertEquals(1, provider.requests.size)
        }
    }

    @Test
    fun refusesTextBeforeStartedWithoutPublishingIt() = runBlocking {
        val provider = FakeProvider(mutableListOf(listOf(
            LlmEvent.TextDelta("turn-1", "Nieprawidłowa odpowiedź"),
            LlmEvent.Completed("turn-1", LlmFinishReason.STOP)
        )))
        var delivered = 0
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy()) { event ->
            if (event is AssistantTurnEvent.TextDelta) delivered++
        }
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR), result)
        assertEquals(0, delivered)
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun refusesToolProposalBeforeStartedWithoutDispatchOrNotification() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(listOf(
            LlmEvent.ToolCallProposed("turn-1", toolProposal()),
            LlmEvent.Completed("turn-1", LlmFinishReason.TOOL_PROPOSAL)
        )))
        var proposed = 0
        val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy()) { event ->
            if (event is AssistantTurnEvent.ToolProposed) proposed++
        }
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR), result)
        assertEquals(0, proposed)
        assertEquals(0, tool.executions)
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun refusesDuplicateStartedBeforeReturningAnyText() = runBlocking {
        val provider = FakeProvider(mutableListOf(listOf(
            LlmEvent.Started("turn-1"),
            LlmEvent.Started("turn-1"),
            LlmEvent.TextDelta("turn-1", "Nie wolno opublikować"),
            LlmEvent.Completed("turn-1", LlmFinishReason.STOP)
        )))
        var delivered = 0
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy()) { event ->
            if (event is AssistantTurnEvent.TextDelta) delivered++
        }
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR), result)
        assertEquals(0, delivered)
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun refusesCompletedWithoutStarted() = runBlocking {
        val provider = FakeProvider(mutableListOf(listOf(
            LlmEvent.Completed("turn-1", LlmFinishReason.STOP)
        )))
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy())
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR), result)
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun refusesUsageBeforeStartAndDuplicateUsage() = runBlocking {
        val streams = listOf(
            listOf(LlmEvent.Usage("turn-1", 1, 1)),
            listOf(
                LlmEvent.Started("turn-1"),
                LlmEvent.Usage("turn-1", 1, 1),
                LlmEvent.Usage("turn-1", 1, 1)
            )
        )
        for (stream in streams) {
            val provider = FakeProvider(mutableListOf(stream))
            val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy())
            assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR), result)
            assertEquals(1, provider.cancelCount)
        }
    }

    @Test
    fun acceptsFailureWithoutStartedWhenModelCannotBeOpened() = runBlocking {
        val unavailable = LlmFailure(LlmFailureCode.MODEL_UNAVAILABLE, retryable = false)
        val provider = FakeProvider(mutableListOf(listOf(LlmEvent.Failed("turn-1", unavailable))))
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(request(), policy())
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_FAILURE, unavailable), result)
        assertEquals(0, provider.cancelCount)
    }

    @Test
    fun reportsProviderFailureWithoutExecutingTools() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(
            mutableListOf(
                listOf(
                    LlmEvent.Started("turn-1"),
                    LlmEvent.Failed(
                        "turn-1",
                        LlmFailure(LlmFailureCode.MODEL_UNAVAILABLE, retryable = true)
                    )
                )
            )
        )
        val result = AssistantTurnCoordinator(provider, registry(tool)).run(request(), policy())

        assertTrue(result is AssistantTurnResult.Failed)
        assertEquals(AssistantTurnFailure.PROVIDER_FAILURE, (result as AssistantTurnResult.Failed).reason)
        assertEquals(LlmFailureCode.MODEL_UNAVAILABLE, result.providerFailure?.code)
        assertEquals(0, tool.executions)
    }

    @Test fun callerEditsCannotChangeMessagePartsOrStopSequencesBetweenToolRounds() = runBlocking {
        val original = LlmContentPart.PlainText("Fikcyjna treść zatwierdzona")
        val parts = mutableListOf<LlmContentPart>(original)
        val stops = mutableListOf("KONIEC")
        val input = request().copy(messages = listOf(LlmMessage(LlmMessageRole.USER, parts)), stopSequences = stops)
        val provider = FakeProvider(mutableListOf(toolRound(), finalRound()))
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(input, policy()) {
            if (it is AssistantTurnEvent.ToolProposed) {
                parts.clear()
                stops.clear()
            }
        }
        assertTrue(result is AssistantTurnResult.Completed)
        assertEquals(2, provider.requests.size)
        provider.requests.forEach { submitted ->
            assertEquals(listOf(original), submitted.messages.first().content)
            assertEquals(listOf("KONIEC"), submitted.stopSequences)
        }
    }

    @Test fun invalidatedMessageIsRejectedBeforeTheProviderReceivesIt() = runBlocking {
        val parts = mutableListOf<LlmContentPart>(LlmContentPart.PlainText("Próba"))
        val input = request().copy(messages = listOf(LlmMessage(LlmMessageRole.USER, parts)))
        parts.clear()
        val provider = FakeProvider(mutableListOf(finalRound()))
        val result = AssistantTurnCoordinator(provider, registry(FakeTool())).run(input, policy())
        assertEquals(AssistantTurnResult.Failed(AssistantTurnFailure.CONTEXT_LIMIT_REACHED), result)
        assertTrue(provider.requests.isEmpty())
        assertEquals(0, provider.cancelCount)
    }

    @Test(timeout = 5000)
    fun cancellationAfterFirstToolFinishedStopsTheSecondToolAndNextRound() = runBlocking {
        val firstTool = FakeTool(id = "document.first")
        val secondTool = FakeTool(id = "document.second")
        val provider = FakeProvider(mutableListOf(
            listOf(
                LlmEvent.Started("turn-1"),
                LlmEvent.ToolCallProposed("turn-1", toolProposal("one").copy(toolId = "document.first")),
                LlmEvent.ToolCallProposed("turn-1", toolProposal("two").copy(toolId = "document.second")),
                LlmEvent.Completed("turn-1", LlmFinishReason.TOOL_PROPOSAL)
            ),
            finalRound()
        ))
        val coordinator = AssistantTurnCoordinator(provider, registry(firstTool, secondTool))
        val completedCalls = mutableListOf<String>()
        var returnedNormally = false

        val turnJob = launch {
            coordinator.run(request(), policy(setOf("document.first", "document.second"))) { event ->
                if (event is AssistantTurnEvent.ToolFinished) {
                    completedCalls += event.proposal.callId
                    if (event.proposal.callId == "one") {
                        // The legal provider flow has already completed. Do not throw manually:
                        // synchronous dispatch must notice that this caller has cancelled the turn.
                        currentCoroutineContext().cancel()
                    }
                }
            }
            returnedNormally = true
        }
        turnJob.join()

        assertTrue(turnJob.isCancelled)
        assertFalse(returnedNormally)
        assertEquals(listOf("one"), completedCalls)
        assertEquals(1, firstTool.executions)
        assertEquals(0, secondTool.executions)
        assertEquals(1, provider.requests.size)
        assertEquals(1, provider.cancelCount)
    }

    @Test(timeout = 5000)
    fun cancellationAfterTheLastToolDoesNotStartAnotherProviderRound() = runBlocking {
        val tool = FakeTool()
        val provider = FakeProvider(mutableListOf(toolRound(), finalRound()))
        val coordinator = AssistantTurnCoordinator(provider, registry(tool))
        var finishedEvents = 0
        var returnedNormally = false

        val turnJob = launch {
            coordinator.run(request(), policy()) { event ->
                if (event is AssistantTurnEvent.ToolFinished) {
                    finishedEvents++
                    currentCoroutineContext().cancel()
                }
            }
            returnedNormally = true
        }
        turnJob.join()

        assertTrue(turnJob.isCancelled)
        assertFalse(returnedNormally)
        assertEquals(1, finishedEvents)
        assertEquals(1, tool.executions)
        assertEquals(1, provider.requests.size)
        assertEquals(1, provider.cancelCount)
    }
}
