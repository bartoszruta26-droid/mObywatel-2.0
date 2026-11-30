// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import kotlinx.coroutines.flow.Flow

/**
 * Runtime-neutral description of one installed voice.
 *
 * The catalogue remains responsible for provenance, licence evidence and artifact
 * verification. This value is only the domain projection passed to a TTS adapter;
 * it is not proof that the files have been verified or that redistribution is allowed.
 */
data class TtsVoiceDescriptor(
    val id: String,
    val version: String,
    val languageTag: String,
    val runtimeId: String,
    val artifactFormat: String,
    val sampleRateHz: Int,
    val licenseId: String
) {
    init {
        require(SAFE_ID.matches(id)) { "Nieprawidłowy identyfikator głosu TTS." }
        require(SAFE_ID.matches(version)) { "Nieprawidłowa wersja głosu TTS." }
        require(LANGUAGE_TAG.matches(languageTag)) { "Nieprawidłowy znacznik języka głosu TTS." }
        require(SAFE_ID.matches(runtimeId)) { "Nieprawidłowy identyfikator runtime TTS." }
        require(SAFE_ID.matches(artifactFormat)) { "Nieprawidłowy format artefaktu TTS." }
        require(sampleRateHz in MIN_SAMPLE_RATE_HZ..MAX_SAMPLE_RATE_HZ) {
            "Częstotliwość próbkowania głosu TTS jest poza obsługiwanym zakresem."
        }
        require(licenseId.isNotBlank() && licenseId.length <= MAX_LICENSE_ID_LENGTH) {
            "Brak identyfikatora licencji głosu TTS."
        }
    }

    companion object {
        const val MIN_SAMPLE_RATE_HZ = 8_000
        const val MAX_SAMPLE_RATE_HZ = 96_000
        const val MAX_LICENSE_ID_LENGTH = 128
        private val SAFE_ID = Regex("^[A-Za-z0-9][A-Za-z0-9._+-]{0,127}$")
        private val LANGUAGE_TAG = Regex("^[A-Za-z]{2,8}(-[A-Za-z0-9]{1,8})*$")
    }
}

enum class TtsCapability {
    SPEED_CONTROL,
    PITCH_CONTROL,
    VOLUME_CONTROL,
    MULTI_SPEAKER,
    STREAMING,
    PROSODY_STYLE_CONTROL,
    PITCH_RANGE_CONTROL,
    WORD_EMPHASIS_CONTROL
}

/** Requested controls are bounded and finite; adapters must reject unsupported non-default controls. */
data class TtsOptions(
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val volume: Float = 1.0f,
    val speakerId: Int? = null,
    val prosodyStyle: TtsProsodyStyle = TtsProsodyStyle.NEUTRAL,
    val pitchRange: TtsPitchRange = TtsPitchRange.MID
) {
    init {
        require(speed.isFinite() && speed in MIN_SPEED..MAX_SPEED) {
            "Tempo mowy musi mieścić się w zakresie 0,5–2,0."
        }
        require(pitch.isFinite() && pitch in MIN_PITCH..MAX_PITCH) {
            "Wysokość głosu musi mieścić się w zakresie 0,5–2,0."
        }
        require(volume.isFinite() && volume in MIN_VOLUME..MAX_VOLUME) {
            "Głośność musi mieścić się w zakresie 0,0–1,0."
        }
        require(speakerId == null || speakerId >= 0) {
            "Identyfikator mówcy nie może być ujemny."
        }
    }

    companion object {
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2.0f
        const val MIN_PITCH = 0.5f
        const val MAX_PITCH = 2.0f
        const val MIN_VOLUME = 0.0f
        const val MAX_VOLUME = 1.0f
    }
}

data class TtsLoadResult(
    val voiceId: String,
    val sampleRateHz: Int,
    val channelCount: Int,
    val capabilities: Set<TtsCapability>
) {
    init {
        require(voiceId.isNotBlank())
        require(sampleRateHz in TtsVoiceDescriptor.MIN_SAMPLE_RATE_HZ..TtsVoiceDescriptor.MAX_SAMPLE_RATE_HZ)
        require(channelCount in MIN_CHANNEL_COUNT..MAX_CHANNEL_COUNT)
    }

    companion object {
        const val MIN_CHANNEL_COUNT = 1
        const val MAX_CHANNEL_COUNT = 2
    }
}

/**
 * One interleaved signed 16-bit little-endian PCM block.
 *
 * The producer transfers ownership of [pcmS16Le] to the collector. Consumers must
 * not mutate the array while an audio sink is reading it.
 */
data class TtsPcmChunk(
    val sequence: Long,
    val sampleRateHz: Int,
    val channelCount: Int,
    val pcmS16Le: ByteArray
) {
    init {
        require(sequence >= 0L) { "Numer bloku PCM nie może być ujemny." }
        require(sampleRateHz in TtsVoiceDescriptor.MIN_SAMPLE_RATE_HZ..TtsVoiceDescriptor.MAX_SAMPLE_RATE_HZ)
        require(channelCount in TtsLoadResult.MIN_CHANNEL_COUNT..TtsLoadResult.MAX_CHANNEL_COUNT)
        require(pcmS16Le.isNotEmpty()) { "Blok PCM nie może być pusty." }
        require(pcmS16Le.size % (BYTES_PER_SAMPLE * channelCount) == 0) {
            "Blok PCM musi zawierać pełną liczbę ramek dla wszystkich kanałów."
        }
    }

    val frameCount: Int
        get() = pcmS16Le.size / (BYTES_PER_SAMPLE * channelCount)

    companion object {
        const val BYTES_PER_SAMPLE = 2
    }
}

/**
 * Platform-neutral TTS contract. Implementations own the native/runtime lifecycle
 * and must not perform network access during synthesis. Flow cancellation must stop
 * generation promptly and release per-request native resources.
 */
interface TtsEngine {
    val engineId: String

    /** Loads one compatible, already-installed voice. A failed load must leave no partial active session. */
    suspend fun load(voice: TtsVoiceDescriptor): TtsLoadResult

    /** Emits ordered PCM chunks. Calling this before a successful load must fail explicitly. */
    fun synthesize(text: String, options: TtsOptions = TtsOptions()): Flow<TtsPcmChunk>

    /** Releases the active voice and native resources; repeated calls must be safe. */
    suspend fun release()
}
