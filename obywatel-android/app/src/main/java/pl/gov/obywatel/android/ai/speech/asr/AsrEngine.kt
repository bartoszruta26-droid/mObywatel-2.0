// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.asr

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.transformWhile

enum class AsrRecognitionMode {
    /** Recognized text is edited as text and is never interpreted as an application command. */
    DICTATION,

    /** Recognized text may be parsed by a separate allowlisted command interpreter. */
    COMMANDS
}

enum class AsrExecutionMode {
    LOCAL_ONLY,
    REMOTE_USER_APPROVED
}

enum class AsrAudioFormat { PCM_S16LE_MONO_16_KHZ }

data class AsrRequest(
    val sessionId: String,
    val languageTag: String = "pl-PL",
    val mode: AsrRecognitionMode = AsrRecognitionMode.DICTATION,
    val executionMode: AsrExecutionMode = AsrExecutionMode.LOCAL_ONLY,
    val maxDurationMs: Long = DEFAULT_MAX_DURATION_MS,
    val emitPartialResults: Boolean = true
) {
    init {
        require(SESSION_ID_PATTERN.matches(sessionId))
        require(LANGUAGE_TAG_PATTERN.matches(languageTag))
        require(maxDurationMs in MIN_DURATION_MS..MAX_DURATION_MS)
    }

    companion object {
        const val MIN_DURATION_MS = 1_000L
        const val DEFAULT_MAX_DURATION_MS = 60_000L
        const val MAX_DURATION_MS = 120_000L
        private val SESSION_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
        private val LANGUAGE_TAG_PATTERN = Regex("^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$")
    }
}

/**
 * Immutable audio chunk. Input bytes are copied and can only be read through another copy.
 * The contract accepts mono signed 16-bit little-endian PCM at 16 kHz; adapters resample
 * device microphone input before handing it to the recognition engine.
 */
class AsrAudioChunk(
    pcmS16le: ByteArray,
    val timestampMs: Long
) {
    private val samples: ByteArray

    val byteCount: Int get() = samples.size

    init {
        require(timestampMs >= 0)
        require(pcmS16le.size in 1..MAX_CHUNK_BYTES)
        require(pcmS16le.size % BYTES_PER_SAMPLE == 0) {
            "PCM S16LE musi zawierać pełną liczbę próbek."
        }
        samples = pcmS16le.copyOf()
    }

    fun copySamples(): ByteArray = samples.copyOf()

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val CHANNEL_COUNT = 1
        const val BYTES_PER_SAMPLE = 2
        const val MAX_CHUNK_BYTES = SAMPLE_RATE_HZ * BYTES_PER_SAMPLE
    }
}

data class AsrWordSegment(
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val confidence: Float?
) {
    override fun toString(): String = "AsrWordSegment(startTimeMs=$startTimeMs, endTimeMs=$endTimeMs)"

    init {
        require(text.isNotBlank())
        require(startTimeMs >= 0 && endTimeMs > startTimeMs && endTimeMs <= AsrRequest.MAX_DURATION_MS)
        require(confidence == null || confidence.isFinite() && confidence in 0.0f..1.0f)
    }
}

data class AsrEngineCapabilities(
    val executionLocation: AsrExecutionLocation,
    val supportedLanguages: Set<String>,
    val supportsPartialResults: Boolean,
    val supportsWordTimestamps: Boolean,
    val maxDurationMs: Long
) {
    init {
        require(supportedLanguages.isNotEmpty())
        require(supportedLanguages.all { LANGUAGE_TAG_PATTERN.matches(it) })
        require(maxDurationMs in AsrRequest.MIN_DURATION_MS..AsrRequest.MAX_DURATION_MS)
    }

    companion object {
        private val LANGUAGE_TAG_PATTERN = Regex("^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$")
    }
}

enum class AsrExecutionLocation { LOCAL, REMOTE }

enum class AsrCompletionReason { END_OF_INPUT, DURATION_LIMIT, USER_STOPPED }

enum class AsrFailureCode {
    MODEL_UNAVAILABLE,
    PERMISSION_DENIED,
    AUDIO_SOURCE_UNAVAILABLE,
    UNSUPPORTED_LANGUAGE,
    RESOURCE_EXHAUSTED,
    NETWORK_DISALLOWED,
    INVALID_AUDIO,
    RUNTIME_FAILURE,
    CANCELLED
}

data class AsrFailure(
    val code: AsrFailureCode,
    val retryable: Boolean
)

sealed interface AsrEvent {
    val sessionId: String

    data class Started(override val sessionId: String) : AsrEvent {
        init { require(SESSION_ID_PATTERN.matches(sessionId)) }
    }

    data class PartialResult(
        override val sessionId: String,
        val text: String,
        val startTimeMs: Long,
        val endTimeMs: Long,
        val confidence: Float?
    ) : AsrEvent {
        override fun toString(): String = "PartialResult(startTimeMs=$startTimeMs, endTimeMs=$endTimeMs)"

        init {
            require(SESSION_ID_PATTERN.matches(sessionId))
            require(text.isNotBlank())
            require(startTimeMs >= 0 && endTimeMs > startTimeMs && endTimeMs <= AsrRequest.MAX_DURATION_MS)
            require(confidence == null || confidence.isFinite() && confidence in 0.0f..1.0f)
        }
    }

    data class FinalResult(
        override val sessionId: String,
        val text: String,
        val segments: List<AsrWordSegment>,
        val startTimeMs: Long,
        val endTimeMs: Long,
        val confidence: Float?
    ) : AsrEvent {
        override fun toString(): String = "FinalResult(startTimeMs=$startTimeMs, endTimeMs=$endTimeMs)"

        init {
            require(SESSION_ID_PATTERN.matches(sessionId))
            require(text.isNotBlank())
            require(startTimeMs >= 0 && endTimeMs > startTimeMs && endTimeMs <= AsrRequest.MAX_DURATION_MS)
            require(confidence == null || confidence.isFinite() && confidence in 0.0f..1.0f)
            require(segments.size <= MAX_SEGMENTS)
            var previousStart = startTimeMs
            for (segment in segments) {
                require(segment.startTimeMs >= previousStart && segment.endTimeMs <= endTimeMs)
                previousStart = segment.startTimeMs
            }
        }

        companion object {
            const val MAX_SEGMENTS = 4_096
        }
    }

    data class Completed(
        override val sessionId: String,
        val reason: AsrCompletionReason
    ) : AsrEvent {
        init { require(SESSION_ID_PATTERN.matches(sessionId)) }
    }

    data class Failed(
        override val sessionId: String,
        val failure: AsrFailure
    ) : AsrEvent {
        init { require(SESSION_ID_PATTERN.matches(sessionId)) }
    }

    companion object {
        private val SESSION_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

/**
 * Runtime-neutral ASR boundary. The provider consumes timestamped PCM chunks and emits
 * partial/final text events. A session terminates with Completed or Failed; cancel() is
 * safe for an unknown session ID. Implementations must not log audio or recognized text.
 */
interface AsrEngine {
    val engineId: String
    val capabilities: AsrEngineCapabilities

    fun transcribe(request: AsrRequest, audio: Flow<AsrAudioChunk>): Flow<AsrEvent>

    suspend fun cancel(sessionId: String)

    suspend fun release()
}

/** Checks execution location on collection before exposing the session audio to the provider. */
class AsrExecutionPolicyEngine(private val provider: AsrEngine) : AsrEngine by provider {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun transcribe(request: AsrRequest, audio: Flow<AsrAudioChunk>): Flow<AsrEvent> = flow {
        val capabilities = provider.capabilities
        if (request.executionMode == AsrExecutionMode.LOCAL_ONLY &&
            capabilities.executionLocation != AsrExecutionLocation.LOCAL
        ) {
            emit(AsrEvent.Failed(request.sessionId, AsrFailure(AsrFailureCode.NETWORK_DISALLOWED, retryable = false)))
            return@flow
        }
        if (capabilities.supportedLanguages.none { it.equals(request.languageTag, ignoreCase = true) }) {
            emit(AsrEvent.Failed(request.sessionId, AsrFailure(AsrFailureCode.UNSUPPORTED_LANGUAGE, retryable = false)))
            return@flow
        }
        val effective = request.copy(
            maxDurationMs = minOf(request.maxDurationMs, capabilities.maxDurationMs),
            emitPartialResults = request.emitPartialResults && capabilities.supportsPartialResults
        )
        val validator = AsrAudioStreamValidator(effective.maxDurationMs)
        val checkedAudio = audio.onEach { chunk ->
            try {
                validator.accept(chunk)
            } catch (_: IllegalArgumentException) {
                throw InvalidSessionAudio()
            }
        }
        var receivedTerminal = false
        emitAll(provider.transcribe(effective, checkedAudio).onEach { event ->
            if (event.sessionId != request.sessionId) throw InvalidSessionEvent()
            val endTimeMs = when (event) {
                is AsrEvent.PartialResult -> event.endTimeMs
                is AsrEvent.FinalResult -> event.endTimeMs
                else -> null
            }
            if (endTimeMs != null && endTimeMs > effective.maxDurationMs) throw InvalidSessionEvent()
        }.filterNot { it is AsrEvent.PartialResult && !effective.emitPartialResults }
            .transformWhile { event ->
                receivedTerminal = event is AsrEvent.Completed || event is AsrEvent.Failed
                emit(event)
                !receivedTerminal
            }.onCompletion { cause ->
                if (cause == null && !receivedTerminal) throw InvalidSessionEvent()
            }.catch { error ->
            val code = when (error) {
                is InvalidSessionAudio -> AsrFailureCode.INVALID_AUDIO
                is InvalidSessionEvent -> AsrFailureCode.RUNTIME_FAILURE
                else -> throw error
            }
            emit(AsrEvent.Failed(request.sessionId, AsrFailure(code, retryable = false)))
        })
    }

    private class InvalidSessionEvent : RuntimeException()
    private class InvalidSessionAudio : RuntimeException()
}
