// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import java.util.Collections
import pl.gov.obywatel.android.CommunicationObservation
import pl.gov.obywatel.android.DiagnosticComponent
import pl.gov.obywatel.android.DiagnosticProtocol
import pl.gov.obywatel.android.DiagnosticStage
import pl.gov.obywatel.android.DiagnosticError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

sealed interface AssistantTurnEvent {
    data class TextDelta(val text: String) : AssistantTurnEvent
    data class ToolProposed(val proposal: LlmToolCallProposal) : AssistantTurnEvent
    data class ToolFinished(
        val proposal: LlmToolCallProposal,
        val result: AssistantToolDispatchResult
    ) : AssistantTurnEvent
}

data class AssistantTurnToolResult(
    val proposal: LlmToolCallProposal,
    val result: AssistantToolDispatchResult
)

sealed interface AssistantTurnResult {
    data class Completed(
        val text: String,
        val toolResults: List<AssistantTurnToolResult>
    ) : AssistantTurnResult

    data class Failed(
        val reason: AssistantTurnFailure,
        val providerFailure: LlmFailure? = null
    ) : AssistantTurnResult
}

enum class AssistantTurnFailure {
    LOCAL_PROVIDER_REQUIRED,
    PROVIDER_FAILURE,
    PROVIDER_PROTOCOL_ERROR,
    TOOL_PROPOSALS_NOT_SUPPORTED,
    TOOL_ROUND_LIMIT_REACHED,
    TOOL_CALL_LIMIT_REACHED,
    CONTEXT_LIMIT_REACHED
}

/**
 * Connects the streaming LLM contract to the allowlisted tool registry.
 *
 * Tool proposals are appended to the assistant transcript and dispatched only
 * through AssistantToolRegistry. Tool outputs are appended as typed, untrusted
 * TOOL messages before the next model round. No tool is invoked directly by LLM.
 */
class AssistantTurnCoordinator(
    private val provider: LlmProvider,
    private val toolRegistry: AssistantToolRegistry,
    private val maxToolRounds: Int = DEFAULT_MAX_TOOL_ROUNDS,
    private val maxToolCallsPerTurn: Int = DEFAULT_MAX_TOOL_CALLS_PER_TURN
) {
    init {
        require(maxToolRounds in 0..MAX_ALLOWED_TOOL_ROUNDS)
        require(maxToolCallsPerTurn in 1..MAX_ALLOWED_TOOL_CALLS_PER_TURN)
    }

    suspend fun run(
        request: LlmRequest,
        policy: AssistantToolSessionPolicy,
        onEvent: suspend (AssistantTurnEvent) -> Unit = {}
    ): AssistantTurnResult {
        val observation = CommunicationObservation(DiagnosticComponent.AI,
            if (provider.capabilities.executionLocation == LlmExecutionLocation.LOCAL) DiagnosticProtocol.LOCAL else DiagnosticProtocol.NONE,
            DiagnosticStage.AI_GENERATION)
        return try {
            val result = runTurn(request, policy, onEvent)
            when (result) {
                is AssistantTurnResult.Completed -> observation.success()
                is AssistantTurnResult.Failed -> observation.failure(when (result.reason) {
                    AssistantTurnFailure.LOCAL_PROVIDER_REQUIRED -> DiagnosticError.CONFIGURATION
                    AssistantTurnFailure.PROVIDER_FAILURE -> DiagnosticError.SERVICE_UNAVAILABLE
                    AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR -> DiagnosticError.PROTOCOL
                    else -> DiagnosticError.CONFIGURATION
                })
            }
            result
        } catch (failure: Exception) {
            observation.failed(failure)
            throw failure
        }
    }

    private suspend fun runTurn(
        request: LlmRequest,
        policy: AssistantToolSessionPolicy,
        onEvent: suspend (AssistantTurnEvent) -> Unit
    ): AssistantTurnResult {
        val completeText = StringBuilder()
        val toolResults = mutableListOf<AssistantTurnToolResult>()
        val seenCallIds = mutableSetOf<String>()
        var toolRounds = 0

        try {
            require(request.messages.size <= LlmRequest.MAX_MESSAGES)
            require(request.stopSequences.size <= LlmRequest.MAX_STOP_SEQUENCES)
            val stops = Collections.unmodifiableList(ArrayList(request.stopSequences))
            val transcript = request.messages.mapTo(mutableListOf()) { message ->
                require(message.content.size <= LlmMessage.MAX_CONTENT_PARTS)
                message.copy(content = Collections.unmodifiableList(ArrayList(message.content)))
            }
            while (true) {
                currentCoroutineContext().ensureActive()
                if (request.executionMode == LlmExecutionMode.LOCAL_ONLY &&
                    provider.capabilities.executionLocation != LlmExecutionLocation.LOCAL
                ) {
                    return AssistantTurnResult.Failed(AssistantTurnFailure.LOCAL_PROVIDER_REQUIRED)
                }
                val roundText = StringBuilder()
                val proposals = mutableListOf<LlmToolCallProposal>()
                var completion: LlmEvent.Completed? = null
                var failure: LlmEvent.Failed? = null

                provider.generate(request.copy(messages = transcript.toList(), stopSequences = stops)).collect { event ->
                    if (event.requestId != request.requestId) {
                        throw AssistantTurnProtocolException("Odpowiedź dostawcy ma inny identyfikator żądania.")
                    }
                    if (completion != null || failure != null) {
                        throw AssistantTurnProtocolException("Zdarzenie dostawcy wystąpiło po zakończeniu rundy.")
                    }
                    when (event) {
                        is LlmEvent.Started -> Unit
                        is LlmEvent.TextDelta -> {
                            if (event.text.length > MAX_TURN_TEXT_UTF16 - completeText.length) {
                                throw StreamLimitExceeded(AssistantTurnFailure.CONTEXT_LIMIT_REACHED)
                            }
                            roundText.append(event.text)
                            completeText.append(event.text)
                            onEvent(AssistantTurnEvent.TextDelta(event.text))
                        }
                        is LlmEvent.ToolCallProposed -> {
                            if (proposals.size >= maxToolCallsPerTurn - toolResults.size) {
                                throw StreamLimitExceeded(AssistantTurnFailure.TOOL_CALL_LIMIT_REACHED)
                            }
                            proposals += event.proposal
                            onEvent(AssistantTurnEvent.ToolProposed(event.proposal))
                        }
                        is LlmEvent.Completed -> {
                            completion = event
                        }
                        is LlmEvent.Failed -> {
                            failure = event
                        }
                        is LlmEvent.Usage -> Unit
                    }
                }

                failure?.let {
                    return AssistantTurnResult.Failed(
                        AssistantTurnFailure.PROVIDER_FAILURE,
                        it.failure
                    )
                }
                val terminal = completion
                    ?: return AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR)

                if (proposals.isEmpty()) {
                    if (terminal.reason == LlmFinishReason.TOOL_PROPOSAL) {
                        return AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR)
                    }
                    return AssistantTurnResult.Completed(completeText.toString(), toolResults.toList())
                }

                if (!provider.capabilities.supportsToolCallProposals) {
                    return AssistantTurnResult.Failed(AssistantTurnFailure.TOOL_PROPOSALS_NOT_SUPPORTED)
                }
                if (terminal.reason != LlmFinishReason.TOOL_PROPOSAL) {
                    return AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR)
                }
                if (toolRounds >= maxToolRounds) {
                    return AssistantTurnResult.Failed(AssistantTurnFailure.TOOL_ROUND_LIMIT_REACHED)
                }
                if (proposals.map { it.callId }.toSet().size != proposals.size ||
                    proposals.any { it.callId in seenCallIds }
                ) {
                    return AssistantTurnResult.Failed(AssistantTurnFailure.TOOL_CALL_LIMIT_REACHED)
                }

                val assistantParts = buildList<LlmContentPart> {
                    if (roundText.isNotEmpty()) add(LlmContentPart.PlainText(roundText.toString()))
                    proposals.forEach { proposal ->
                        add(
                            LlmContentPart.ToolCallRequest(
                                callId = proposal.callId,
                                toolId = proposal.toolId,
                                argumentsJson = proposal.argumentsJson
                            )
                        )
                    }
                }
                if (transcript.size + 1 + proposals.size > LlmRequest.MAX_MESSAGES) {
                    return AssistantTurnResult.Failed(AssistantTurnFailure.CONTEXT_LIMIT_REACHED)
                }
                transcript += LlmMessage(LlmMessageRole.ASSISTANT, assistantParts)

                proposals.forEach { proposal ->
                    currentCoroutineContext().ensureActive()
                    seenCallIds += proposal.callId
                    val dispatch = toolRegistry.dispatch(proposal, policy)
                    currentCoroutineContext().ensureActive()
                    toolResults += AssistantTurnToolResult(proposal, dispatch)
                    val output = dispatch.toUntrustedOutput()
                    transcript += LlmMessage(
                        LlmMessageRole.TOOL,
                        listOf(
                            LlmContentPart.UntrustedToolOutput(
                                toolId = proposal.toolId,
                                callId = proposal.callId,
                                text = output
                            )
                        )
                    )
                    onEvent(AssistantTurnEvent.ToolFinished(proposal, dispatch))
                }
                toolRounds++
            }
        } catch (cancelled: CancellationException) {
            cancelGeneration(request.requestId)
            throw cancelled
        } catch (limit: StreamLimitExceeded) {
            cancelGeneration(request.requestId)
            return AssistantTurnResult.Failed(limit.failure)
        } catch (_: AssistantTurnProtocolException) {
            cancelGeneration(request.requestId)
            return AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_PROTOCOL_ERROR)
        } catch (_: IllegalArgumentException) {
            return AssistantTurnResult.Failed(AssistantTurnFailure.CONTEXT_LIMIT_REACHED)
        } catch (_: Exception) {
            return AssistantTurnResult.Failed(AssistantTurnFailure.PROVIDER_FAILURE)
        }
    }

    private suspend fun cancelGeneration(requestId: String) {
        withContext(NonCancellable) {
            runCatching { provider.cancel(requestId) }
        }
    }

    private fun AssistantToolDispatchResult.toUntrustedOutput(): String = when (this) {
        is AssistantToolDispatchResult.Executed -> when (val value = result) {
            is AssistantToolResult.Success -> value.output.ifEmpty { "Narzędzie zakończyło działanie bez treści wyniku." }
            is AssistantToolResult.Failure -> "Narzędzie zakończyło się błędem: ${value.code.name}"
        }
        is AssistantToolDispatchResult.Rejected -> "Wywołanie narzędzia odrzucono: ${reason.name}"
        AssistantToolDispatchResult.ConfirmationDeclined -> "Użytkownik odmówił potwierdzenia działania."
    }

    private class StreamLimitExceeded(val failure: AssistantTurnFailure) : RuntimeException()

    private class AssistantTurnProtocolException(message: String) : IllegalStateException(message)

    companion object {
        const val MAX_TURN_TEXT_UTF16 = 262_144
        const val DEFAULT_MAX_TOOL_ROUNDS = 3
        const val MAX_ALLOWED_TOOL_ROUNDS = 8
        const val DEFAULT_MAX_TOOL_CALLS_PER_TURN = 8
        const val MAX_ALLOWED_TOOL_CALLS_PER_TURN = 32
    }
}
