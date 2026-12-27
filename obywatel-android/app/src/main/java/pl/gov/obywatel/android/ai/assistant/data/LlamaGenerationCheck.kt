// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.gov.obywatel.android.ai.assistant.domain.*

/** Fixed synthetic text-only test, initiated from the local UI. No external
 * endpoints, document content, model output execution or persistent readiness flag. */
internal enum class LlamaGenerationCheckResult {
    GENERATED_TEXT, NO_RESULT, TIMED_OUT, FAILED, BUSY
}

internal const val POLISH_CHECK = "Odpowiedz jednym słowem po polsku. Jakie miasto jest stolicą Polski?"

internal fun passedPolishCheck(answer: String): Boolean =
    answer.trim().trimEnd('.', '!').trimEnd().equals("Warszawa", ignoreCase = true)

internal object LlamaGenerationCheck {
    private const val OUTPUT_TOKENS = 16
    private const val TIMEOUT_MS = 120_000L

    suspend fun check(provider: LlmProvider, modelId: LlmModelId, polishCheck: Boolean = false, timeoutMs: Long = TIMEOUT_MS): LlamaGenerationCheckResult {
        return try {
            val result = try {
                if (provider.capabilities.executionLocation != LlmExecutionLocation.LOCAL ||
                    provider.capabilities.supportsToolCallProposals) {
                    LlamaGenerationCheckResult.FAILED
                } else {
                    withTimeoutOrNull(timeoutMs.coerceIn(TIMEOUT_MS, 300_000L)) {
                        val id = UUID.randomUUID().toString()
                        val request = LlmRequest(id, modelId,
                            listOf(LlmMessage(LlmMessageRole.USER,
                                listOf(LlmContentPart.PlainText(if (polishCheck) POLISH_CHECK else "Reply with the word OK.")))),
                            maxOutputTokens = OUTPUT_TOKENS, temperature = 0f,
                            executionMode = LlmExecutionMode.LOCAL_ONLY)
                        var started = false
                        var terminal = false
                        var completed = false
                        var outputTokens: Int? = null
                        val answer = StringBuilder()
                        provider.generate(request).collect { event ->
                            check(event.requestId == id && !terminal)
                            when (event) {
                                is LlmEvent.Started -> { check(!started); started = true }
                                is LlmEvent.TextDelta -> {
                                    check(started && outputTokens == null)
                                    check(event.text.length <= 4096 - answer.length)
                                    answer.append(event.text)
                                }
                                is LlmEvent.Usage -> {
                                    check(started && outputTokens == null && event.outputTokens in 0..OUTPUT_TOKENS)
                                    check(event.inputTokens > 0 &&
                                        event.inputTokens.toLong() + OUTPUT_TOKENS <= provider.capabilities.maxContextTokens.toLong())
                                    outputTokens = event.outputTokens
                                }
                                is LlmEvent.Completed -> {
                                    check(started && outputTokens != null && event.reason != LlmFinishReason.TOOL_PROPOSAL)
                                    terminal = true
                                    completed = true
                                }
                                is LlmEvent.Failed -> { terminal = true }
                                is LlmEvent.ToolCallProposed -> error("Unexpected tool proposal")
                            }
                        }
                        when {
                            !completed || !isValidLocalLlmText(answer.toString()) -> LlamaGenerationCheckResult.FAILED
                            polishCheck && !passedPolishCheck(answer.toString()) -> LlamaGenerationCheckResult.FAILED
                            answer.isNotBlank() && (outputTokens ?: 0) > 0 -> LlamaGenerationCheckResult.GENERATED_TEXT
                            else -> LlamaGenerationCheckResult.NO_RESULT
                        }
                    } ?: LlamaGenerationCheckResult.TIMED_OUT
                }
            } finally {
                withContext(NonCancellable) { provider.release() }
            }
            currentCoroutineContext().ensureActive()
            result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            LlamaGenerationCheckResult.FAILED
        }
    }
}
