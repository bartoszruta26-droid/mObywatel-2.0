// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.gov.obywatel.android.ai.assistant.domain.*

/** Bounded local text generation. Never interprets output as tool calls. */
internal object LlamaLocalReply {
    const val MAX_OUTPUT_TOKENS = 128
    const val MAX_REPLY_CHARS = 4096
    private const val TIMEOUT_MS = 120_000L

    const val MAX_HISTORY_CHARS = 1000
    const val MAX_HISTORY_TURNS = 2

    /** Keep whole recent user/assistant pairs. Never include a different chat. */
    fun boundedHistory(history: List<LlmMessage>): List<LlmMessage> {
        val retained = mutableListOf<LlmMessage>()
        var remaining = MAX_HISTORY_CHARS
        var end = history.size
        repeat(MAX_HISTORY_TURNS) {
            if (end < 2) return retained.toList()
            val pair = history.subList(end - 2, end)
            if (pair[0].role != LlmMessageRole.USER || pair[1].role != LlmMessageRole.ASSISTANT)
                return retained.toList()
            val parts = pair.map { it.content.singleOrNull() as? LlmContentPart.PlainText
                ?: return retained.toList() }
            val lengths = parts.sumOf { it.text.length.toLong() }
            if (lengths > remaining || parts.any { it.text.isBlank() || '\u0000' in it.text })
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
        history: List<LlmMessage> = emptyList()): String? {
        return try {
            try {
                require(question.isNotBlank() && question.length <= 2000)
                require(provider.capabilities.executionLocation == LlmExecutionLocation.LOCAL &&
                    !provider.capabilities.supportsToolCallProposals)
                withTimeoutOrNull(TIMEOUT_MS) {
                    val id = UUID.randomUUID().toString()
                    val request = LlmRequest(id, modelId,
                        boundedHistory(history) + LlmMessage(LlmMessageRole.USER, listOf(LlmContentPart.PlainText(question))),
                        maxOutputTokens = MAX_OUTPUT_TOKENS, executionMode = LlmExecutionMode.LOCAL_ONLY)
                    val answer = StringBuilder()
                    var started = false
                    var terminal = false
                    var completed = false
                    var tokens: Int? = null
                    provider.generate(request).collect { event ->
                        check(event.requestId == id && !terminal)
                        when (event) {
                            is LlmEvent.Started -> { check(!started); started = true }
                            is LlmEvent.TextDelta -> {
                                check(started && tokens == null)
                                check(event.text.length <= MAX_REPLY_CHARS - answer.length)
                                answer.append(event.text)
                            }
                            is LlmEvent.Usage -> {
                                check(started && tokens == null && event.outputTokens in 0..MAX_OUTPUT_TOKENS)
                                tokens = event.outputTokens
                            }
                            is LlmEvent.Completed -> {
                                check(started && tokens != null && event.reason != LlmFinishReason.TOOL_PROPOSAL)
                                terminal = true
                                completed = true
                            }
                            is LlmEvent.Failed -> { terminal = true }
                            is LlmEvent.ToolCallProposed -> error("Text-only provider required")
                        }
                    }
                    answer.toString().takeIf { completed && (tokens ?: 0) > 0 && it.isNotBlank() }
                }
            } finally {
                withContext(NonCancellable) { provider.release() }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
}
