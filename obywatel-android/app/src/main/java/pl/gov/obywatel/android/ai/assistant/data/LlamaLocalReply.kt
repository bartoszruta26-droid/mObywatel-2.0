// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.util.UUID
import pl.gov.obywatel.android.AppDiagnostics
import pl.gov.obywatel.android.AssistantHistoryMessage
import pl.gov.obywatel.android.DiagnosticBuffer
import pl.gov.obywatel.android.DiagnosticLevel
import pl.gov.obywatel.android.DiagnosticComponent
import pl.gov.obywatel.android.DiagnosticProtocol
import pl.gov.obywatel.android.DiagnosticStage
import pl.gov.obywatel.android.DiagnosticOutcome
import pl.gov.obywatel.android.DiagnosticError
import pl.gov.obywatel.android.DiagnosticOperationIds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.gov.obywatel.android.ai.assistant.domain.*

/** Local observation only; elapsed time includes preparation, generation and release. */
internal data class LocalReplyMetrics(
    val inputTokens: Int, val outputTokens: Int, val elapsedMillis: Long,
    val memoryBefore: LocalReplyMemory? = null,
    val memoryAfterRelease: LocalReplyMemory? = null,
    val endedByLimit: Boolean = false,
    val firstTextMillis: Long? = null
) {
    init {
        require(inputTokens >= 0 && outputTokens > 0 && elapsedMillis >= 0)
        require(firstTextMillis == null || firstTextMillis in 0L..elapsedMillis)
    }

    /** Includes preparation and release; not the native decoding throughput. */
    fun observedReplyTokensPerSecond(): Double? =
        if (elapsedMillis > 0) outputTokens * 1000.0 / elapsedMillis else null
}

/** Bounded local text generation. Never interprets output as tool calls. */
internal object LlamaLocalReply {
    const val MAX_OUTPUT_TOKENS = 128
    const val MAX_REPLY_CHARS = 4096
    private const val TIMEOUT_MS = 120_000L

    val outputChoices = listOf(128, 256, 512, 768, 1024, 1536, 2048, 3072, 4096, 5120, 6144, 8192, 12288, 16384)

    fun outputBudget(profile: LocalReplyProfile, longReply: Boolean, selected: Int = 0): Int = when {
        !longReply -> profile.outputTokens
        selected in outputChoices -> minOf(selected, profile.contextTokens - 1)
        else -> minOf(profile.contextTokens / 2, 5120)
    }

    fun deadlineMs(profile: LocalReplyProfile, longReply: Boolean, selected: Int = 0): Long =
        if (longReply) maxOf(TIMEOUT_MS * profile.scale, 120_000L + outputBudget(profile, true, selected) * 500L)
        else TIMEOUT_MS * profile.scale

    const val MAX_HISTORY_CHARS = 1000
    const val MAX_HISTORY_TURNS = 2

    /** Convert a contiguous suffix of stored turns without dropping intervening messages. */
    fun boundedStoredHistory(history: List<AssistantHistoryMessage>, profile: LocalReplyProfile = LocalReplyProfile.STANDARD): List<LlmMessage> =
        boundedHistory(history.takeLast(profile.historyTurns * 2)
            .takeLastWhile { it.text.isNotBlank() && isValidLocalLlmText(it.text) }
            .map { message ->
                LlmMessage(if (message.user) LlmMessageRole.USER else LlmMessageRole.ASSISTANT,
                    listOf(LlmContentPart.PlainText(message.text)))
            }, profile)

    /** Keep whole recent user/assistant pairs. Never include a different chat. */
    fun boundedHistory(history: List<LlmMessage>, profile: LocalReplyProfile = LocalReplyProfile.STANDARD): List<LlmMessage> {
        return recentPairs(history, profile.historyChars, profile.historyTurns)
    }

    fun contextHistory(history: List<LlmMessage>, questionLength: Int): List<LlmMessage> =
        recentPairs(history, (130_900 - questionLength).coerceIn(0, 64_000),
            minOf(30, (LlmRequest.MAX_MESSAGES - 1) / 2))

    private fun recentPairs(history: List<LlmMessage>, chars: Int, turns: Int): List<LlmMessage> {
        val retained = mutableListOf<LlmMessage>()
        var remaining = chars
        var end = history.size
        repeat(turns) {
            if (end < 2) return retained.toList()
            val pair = history.subList(end - 2, end)
            if (pair[0].role != LlmMessageRole.USER || pair[1].role != LlmMessageRole.ASSISTANT)
                return retained.toList()
            val parts = pair.map { it.content.singleOrNull() as? LlmContentPart.PlainText
                ?: return retained.toList() }
            val lengths = parts.sumOf { it.text.length.toLong() }
            if (lengths > remaining || parts.any { it.text.isBlank() || !isValidLocalLlmText(it.text) })
                return retained.toList()
            retained.addAll(0, pair.mapIndexed { i, message ->
                LlmMessage(message.role, listOf(parts[i].copy()))
            })
            remaining -= lengths.toInt()
            end -= 2
        }
        return retained.toList()
    }

    suspend fun generate(provider: LlmProvider, modelId: LlmModelId, question: String,
        history: List<LlmMessage> = emptyList(),
        diagnosticLog: DiagnosticBuffer = AppDiagnostics.log,
        onPreview: (String) -> Unit = {},
        onMetrics: (LocalReplyMetrics) -> Unit = {},
        memorySampler: () -> LocalReplyMemory? = LocalReplyMemory::sample,
        profile: LocalReplyProfile = LocalReplyProfile.STANDARD,
        longReply: Boolean = false, selectedOutput: Int = 0, flexible: Boolean = false): String? {
        val window = if (flexible) provider.capabilities.maxContextTokens else profile.contextTokens
        val budget = minOf(window - 1, if (flexible && longReply && selectedOutput in outputChoices) selectedOutput
            else outputBudget(profile, longReply, selectedOutput))
        val operation = DiagnosticOperationIds.next()
        val startedAt = System.nanoTime()
        fun record(level: DiagnosticLevel, outcome: DiagnosticOutcome, error: DiagnosticError? = null) {
            diagnosticLog.record(level, DiagnosticComponent.AI, DiagnosticProtocol.LOCAL,
                DiagnosticStage.AI_GENERATION, outcome,
                elapsedMillis = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0),
                error = error, operationId = operation)
        }
        record(DiagnosticLevel.VERBOSE, DiagnosticOutcome.START)
        var timedOut = false
        var providerFailure: LlmFailureCode? = null
        var inputTokens = 0
        var outputTokens = 0
        var endedByLimit = false
        var firstTextMillis: Long? = null
        var memoryBefore: LocalReplyMemory? = null
        fun sampleMemory(): LocalReplyMemory? = try { memorySampler() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { null }
            catch (_: LinkageError) { null }
        return try {
            val result = try {
                require(question.isNotBlank() && question.length <= (if (flexible) 120_000 else profile.questionChars) && isValidLocalLlmText(question))
                require(provider.capabilities.executionLocation == LlmExecutionLocation.LOCAL &&
                    !provider.capabilities.supportsToolCallProposals)
                require(provider.capabilities.maxContextTokens >= window)
                memoryBefore = sampleMemory()
                withTimeoutOrNull(deadlineMs(profile, longReply, selectedOutput) +
                    if (flexible) minOf(3_600_000L, question.length * 150L + budget * 500L) else 0L) {
                    val id = UUID.randomUUID().toString()
                    val request = LlmRequest(id, modelId,
                        (if (flexible) contextHistory(history, question.length) else boundedHistory(history, profile)) + LlmMessage(LlmMessageRole.USER, listOf(LlmContentPart.PlainText(question))),
                        maxOutputTokens = budget, extendedLocalOutput = budget > LlmRequest.MAX_OUTPUT_TOKENS, executionMode = LlmExecutionMode.LOCAL_ONLY)
                    val answer = StringBuilder()
                    var started = false
                    var terminal = false
                    var completed = false
                    var tokens: Int? = null
                    var publishedLength = 0
                    provider.generate(request).collect { event ->
                        check(event.requestId == id && !terminal)
                        when (event) {
                            is LlmEvent.Started -> { check(!started); started = true }
                            is LlmEvent.TextDelta -> {
                                check(started && tokens == null)
                                val charLimit = if (longReply) maxOf(MAX_REPLY_CHARS * profile.scale, budget * 12) else MAX_REPLY_CHARS * profile.scale
                                check(event.text.length <= charLimit - answer.length)
                                answer.append(event.text)
                                // A provider delta can end halfway through a surrogate pair.
                                // Defer only that final code unit; reject malformed internal text.
                                val previewLength = if (answer.isNotEmpty() &&
                                    answer[answer.lastIndex].isHighSurrogate()) answer.length - 1
                                    else answer.length
                                if (longReply && publishedLength > 0 && previewLength - publishedLength < 32) return@collect
                                val preview = answer.substring(0, previewLength)
                                check(isValidLocalLlmText(preview))
                                if (firstTextMillis == null && preview.isNotBlank()) {
                                    firstTextMillis = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0)
                                }
                                if (preview.length > publishedLength) {
                                    publishedLength = preview.length
                                    onPreview(preview)
                                }
                            }
                            is LlmEvent.Usage -> {
                                check(started && tokens == null && event.outputTokens in 0..budget)
                                val reserved = if (longReply || flexible) maxOf(1, event.outputTokens) else budget
                                check(event.inputTokens in 1..(window - reserved))
                                tokens = event.outputTokens
                                inputTokens = event.inputTokens
                                outputTokens = event.outputTokens
                            }
                            is LlmEvent.Completed -> {
                                check(started && tokens != null && event.reason != LlmFinishReason.TOOL_PROPOSAL)
                                terminal = true
                                completed = true
                                endedByLimit = event.reason == LlmFinishReason.LENGTH
                            }
                            is LlmEvent.Failed -> { terminal = true; providerFailure = event.failure.code }
                            is LlmEvent.ToolCallProposed -> error("Text-only provider required")
                        }
                    }
                    answer.toString().takeIf { completed && (tokens ?: 0) > 0 && it.isNotBlank() && isValidLocalLlmText(it) }.orEmpty()
                }.also { timedOut = it == null }
            } finally {
                withContext(NonCancellable) { provider.release() }
            }
            currentCoroutineContext().ensureActive()
            if (!result.isNullOrBlank()) {
                val metrics = LocalReplyMetrics(inputTokens, outputTokens,
                    ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0),
                    memoryBefore, sampleMemory(), endedByLimit = endedByLimit,
                    firstTextMillis = firstTextMillis)
                currentCoroutineContext().ensureActive()
                onMetrics(metrics)
                record(DiagnosticLevel.DEBUG, DiagnosticOutcome.OK)
                result
            } else {
                if (!timedOut && providerFailure == LlmFailureCode.CANCELLED) {
                    record(DiagnosticLevel.DEBUG, DiagnosticOutcome.CANCELLED)
                } else {
                    val failure = if (timedOut) DiagnosticError.TIMEOUT else when (providerFailure) {
                        LlmFailureCode.INVALID_REQUEST -> DiagnosticError.CONFIGURATION
                        LlmFailureCode.PERMISSION_REQUIRED, LlmFailureCode.NETWORK_DISALLOWED -> DiagnosticError.PERMISSION
                        LlmFailureCode.RUNTIME_FAILURE, LlmFailureCode.RESOURCE_EXHAUSTED -> DiagnosticError.OTHER
                        else -> DiagnosticError.SERVICE_UNAVAILABLE
                    }
                    record(DiagnosticLevel.ERROR, DiagnosticOutcome.ERROR, failure)
                }
                null
            }
        } catch (cancelled: CancellationException) {
            record(DiagnosticLevel.DEBUG, DiagnosticOutcome.CANCELLED)
            throw cancelled
        } catch (_: IllegalArgumentException) {
            record(DiagnosticLevel.ERROR, DiagnosticOutcome.ERROR, DiagnosticError.CONFIGURATION)
            null
        } catch (_: Exception) {
            record(DiagnosticLevel.ERROR, DiagnosticOutcome.ERROR, DiagnosticError.OTHER)
            null
        }
    }
}
