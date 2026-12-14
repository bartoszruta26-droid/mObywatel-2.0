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

/** Single-turn local text generation. Never interprets output as tool calls. */
internal object LlamaLocalReply {
    const val MAX_OUTPUT_TOKENS = 128
    const val MAX_REPLY_CHARS = 4096
    private const val TIMEOUT_MS = 120_000L

    suspend fun generate(provider: LlmProvider, modelId: LlmModelId, question: String): String? {
        return try {
            try {
                require(question.isNotBlank() && question.length <= 2000)
                require(provider.capabilities.executionLocation == LlmExecutionLocation.LOCAL &&
                    !provider.capabilities.supportsToolCallProposals)
                withTimeoutOrNull(TIMEOUT_MS) {
                    val id = UUID.randomUUID().toString()
                    val request = LlmRequest(id, modelId,
                        listOf(LlmMessage(LlmMessageRole.USER, listOf(LlmContentPart.PlainText(question)))),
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
