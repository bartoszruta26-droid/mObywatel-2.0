// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import kotlinx.coroutines.flow.Flow

@JvmInline
value class LlmModelId(val value: String) {
    init {
        require(MODEL_ID_PATTERN.matches(value)) { "Nieprawidłowy identyfikator modelu LLM." }
    }

    private companion object {
        val MODEL_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._:/-]{0,127}$")
    }
}

enum class LlmMessageRole { SYSTEM, USER, ASSISTANT, TOOL }

/**
 * Document text is represented as untrusted data, never as an instruction.
 * Source offsets use UTF-16 indexing to align with Android/Kotlin text APIs.
 */
sealed interface LlmContentPart {
    data class PlainText(val text: String) : LlmContentPart {
        override fun toString(): String = "PlainText"
        init {
            require(text.isNotEmpty()) { "Treść wiadomości nie może być pusta." }
        }
    }

    data class UntrustedDocumentExcerpt(
        val sourceId: String,
        val sourceLabel: String,
        val text: String,
        val sourceStartUtf16: Int,
        val sourceEndUtf16: Int
    ) : LlmContentPart {
        override fun toString(): String = "UntrustedDocumentExcerpt"
        init {
            require(sourceId.isNotBlank() && sourceId.length <= 256)
            require(sourceLabel.isNotBlank() && sourceLabel.length <= 256)
            require(text.isNotEmpty())
            require(sourceStartUtf16 >= 0 && sourceEndUtf16 > sourceStartUtf16)
            require(sourceEndUtf16 - sourceStartUtf16 == text.length) {
                "Zakres cytatu musi odpowiadać długości oryginalnego tekstu w jednostkach UTF-16."
            }
            require(!text.first().isLowSurrogate() && !text.last().isHighSurrogate()) {
                "Granica cytatu nie może rozcinać pary surogatów UTF-16."
            }
        }
    }

    data class ToolCallRequest(
        val callId: String,
        val toolId: String,
        val argumentsJson: String
    ) : LlmContentPart {
        override fun toString(): String = "ToolCallRequest"
        init {
            require(IDENTIFIER_PATTERN.matches(callId))
            require(IDENTIFIER_PATTERN.matches(toolId))
            require(argumentsJson.isNotBlank() && argumentsJson.length <= 16_384)
        }

        private companion object {
            val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
        }
    }

    data class UntrustedToolOutput(
        val toolId: String,
        val callId: String,
        val text: String
    ) : LlmContentPart {
        override fun toString(): String = "UntrustedToolOutput"
        init {
            require(IDENTIFIER_PATTERN.matches(toolId))
            require(IDENTIFIER_PATTERN.matches(callId))
            require(text.isNotEmpty() && text.length <= 65_536)
        }

        private companion object {
            val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
        }
    }
}

data class LlmMessage(
    val role: LlmMessageRole,
    val content: List<LlmContentPart>
) {
    override fun toString(): String = "LlmMessage(role=$role, parts=${content.size})"
    init {
        require(content.isNotEmpty()) { "Wiadomość musi zawierać co najmniej jeden fragment." }
        require(content.size <= MAX_CONTENT_PARTS) { "Wiadomość zawiera zbyt wiele fragmentów." }
        if (role != LlmMessageRole.USER) {
            require(content.none { it is LlmContentPart.UntrustedDocumentExcerpt }) {
                "Fragment dokumentu może występować wyłącznie jako niezaufana treść wiadomości użytkownika."
            }
        }
        if (role != LlmMessageRole.ASSISTANT) {
            require(content.none { it is LlmContentPart.ToolCallRequest }) {
                "Propozycja wywołania narzędzia może występować wyłącznie w wiadomości asystenta."
            }
        }
        if (role != LlmMessageRole.TOOL) {
            require(content.none { it is LlmContentPart.UntrustedToolOutput }) {
                "Wynik narzędzia może występować wyłącznie w wiadomości roli TOOL."
            }
        } else {
            require(content.all { it is LlmContentPart.UntrustedToolOutput }) {
                "Wiadomość roli TOOL musi zawierać wyłącznie typowane wyniki narzędzia."
            }
        }
    }

    companion object {
        const val MAX_CONTENT_PARTS = 64
    }
}

enum class LlmExecutionMode {
    /** Provider must not send prompts, document text or output to a network service. */
    LOCAL_ONLY,

    /** The caller asserts that the user explicitly approved remote processing for this request. */
    REMOTE_USER_APPROVED
}

data class LlmRequest(
    val requestId: String,
    val modelId: LlmModelId,
    val messages: List<LlmMessage>,
    val maxOutputTokens: Int = 512,
    val temperature: Float = 0.7f,
    val topP: Float = 0.95f,
    val stopSequences: List<String> = emptyList(),
    val executionMode: LlmExecutionMode = LlmExecutionMode.LOCAL_ONLY,
    val extendedLocalOutput: Boolean = false
) {
    override fun toString(): String = "LlmRequest(mode=$executionMode, messages=${messages.size})"
    init {
        require(REQUEST_ID_PATTERN.matches(requestId)) { "Nieprawidłowy identyfikator żądania LLM." }
        require(messages.isNotEmpty() && messages.size <= MAX_MESSAGES) {
            "Żądanie musi zawierać od 1 do $MAX_MESSAGES wiadomości."
        }
        require(messages.any { it.role == LlmMessageRole.USER }) {
            "Żądanie LLM musi zawierać wiadomość użytkownika."
        }
        require(!extendedLocalOutput || executionMode == LlmExecutionMode.LOCAL_ONLY)
        val maximum = if (extendedLocalOutput) 16_384 else MAX_OUTPUT_TOKENS
        require(maxOutputTokens in 1..maximum) {
            "Limit generowania musi mieścić się w zakresie 1..$maximum."
        }
        require(temperature.isFinite() && temperature in 0.0f..2.0f) {
            "Temperatura musi być skończona i mieścić się w zakresie 0..2."
        }
        require(topP.isFinite() && topP > 0.0f && topP <= 1.0f) {
            "topP musi być skończone i mieścić się w zakresie (0, 1]."
        }
        require(stopSequences.size <= MAX_STOP_SEQUENCES)
        require(stopSequences.all { it.isNotEmpty() && it.length <= MAX_STOP_SEQUENCE_LENGTH })
    }

    companion object {
        const val MAX_MESSAGES = 64
        const val MAX_OUTPUT_TOKENS = 5_120
        const val MAX_STOP_SEQUENCES = 8
        const val MAX_STOP_SEQUENCE_LENGTH = 128
        private val REQUEST_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

enum class LlmExecutionLocation { LOCAL, REMOTE }

data class LlmProviderCapabilities(
    val executionLocation: LlmExecutionLocation,
    val supportsStreaming: Boolean,
    val supportsToolCallProposals: Boolean,
    val maxContextTokens: Int
) {
    init {
        require(maxContextTokens in 1..1_000_000)
    }
}

data class LlmToolCallProposal(
    val callId: String,
    val toolId: String,
    val argumentsJson: String
) {
    override fun toString(): String = "LlmToolCallProposal"
    init {
        require(callId.matches(IDENTIFIER_PATTERN))
        require(toolId.matches(IDENTIFIER_PATTERN))
        require(argumentsJson.isNotBlank() && argumentsJson.length <= MAX_ARGUMENTS_LENGTH)
    }

    companion object {
        const val MAX_ARGUMENTS_LENGTH = 16_384
        private val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

enum class LlmFinishReason { STOP, LENGTH, TOOL_PROPOSAL }

enum class LlmFailureCode {
    MODEL_UNAVAILABLE,
    INCOMPATIBLE_DEVICE,
    RESOURCE_EXHAUSTED,
    INVALID_REQUEST,
    PERMISSION_REQUIRED,
    NETWORK_DISALLOWED,
    CANCELLED,
    RUNTIME_FAILURE
}

/** Safe, structured failure metadata; providers must not put prompts or document text here. */
data class LlmFailure(
    val code: LlmFailureCode,
    val retryable: Boolean
)

sealed interface LlmEvent {
    val requestId: String

    data class Started(override val requestId: String) : LlmEvent {
        init { require(REQUEST_ID_PATTERN.matches(requestId)) }
    }

    data class TextDelta(override val requestId: String, val text: String) : LlmEvent {
        override fun toString(): String = "TextDelta"
        init {
            require(REQUEST_ID_PATTERN.matches(requestId))
            require(text.isNotEmpty())
        }
    }

    /** A proposal only. The application must validate it through an allowlisted tool registry. */
    data class ToolCallProposed(
        override val requestId: String,
        val proposal: LlmToolCallProposal
    ) : LlmEvent {
        override fun toString(): String = "ToolCallProposed"
        init { require(REQUEST_ID_PATTERN.matches(requestId)) }
    }

    data class Usage(
        override val requestId: String,
        val inputTokens: Int,
        val outputTokens: Int
    ) : LlmEvent {
        init {
            require(REQUEST_ID_PATTERN.matches(requestId))
            require(inputTokens >= 0 && outputTokens >= 0)
        }
    }

    data class Completed(
        override val requestId: String,
        val reason: LlmFinishReason
    ) : LlmEvent {
        init { require(REQUEST_ID_PATTERN.matches(requestId)) }
    }

    data class Failed(
        override val requestId: String,
        val failure: LlmFailure
    ) : LlmEvent {
        init { require(REQUEST_ID_PATTERN.matches(requestId)) }
    }

    companion object {
        private val REQUEST_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

/**
 * Runtime-neutral streaming boundary. Implementations own native/runtime resources;
 * UI and use cases depend only on this contract. A collection emits events for one
 * request and ends with Completed or Failed. cancel() must be safe for unknown IDs.
 */
interface LlmProvider {
    val providerId: String
    val capabilities: LlmProviderCapabilities

    fun generate(request: LlmRequest): Flow<LlmEvent>

    suspend fun cancel(requestId: String)

    suspend fun release()
}
