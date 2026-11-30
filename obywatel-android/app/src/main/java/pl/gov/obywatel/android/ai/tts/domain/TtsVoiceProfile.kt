// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

/**
 * Domain contract for speaker-specific voice profiles.
 *
 * This layer stores references and provenance metadata only. Audio samples,
 * speaker embeddings and model weights belong in encrypted app-private storage.
 * No cloud upload or model training is implied by creating a profile.
 */
enum class TtsVoiceAdaptationMode {
    ZERO_SHOT_REFERENCE,
    SPEAKER_EMBEDDING,
    PARAMETER_EFFICIENT_ADAPTATION,
    FULL_FINE_TUNING
}

enum class TtsVoiceConsentStatus {
    NOT_PROVIDED,
    GRANTED,
    REVOKED,
    EXPIRED
}

enum class TtsVoiceUsageScope {
    PERSONAL_SYNTHESIS,
    MODEL_ADAPTATION,
    COMMERCIAL_USE,
    EXPORT_PROFILE,
    PUBLIC_DEMONSTRATION
}

enum class TtsVoiceSampleQuality {
    UNASSESSED,
    ACCEPTABLE,
    NEEDS_REVIEW,
    REJECTED
}

data class TtsVoiceConsent(
    val status: TtsVoiceConsentStatus,
    val scopes: Set<TtsVoiceUsageScope>,
    val grantedAtEpochMs: Long?,
    val expiresAtEpochMs: Long?,
    val evidenceReference: String?,
    val speakerConfirmedIdentity: Boolean
) {
    fun allows(scope: TtsVoiceUsageScope, nowEpochMs: Long): Boolean {
        if (status != TtsVoiceConsentStatus.GRANTED || scope !in scopes) return false
        if (!speakerConfirmedIdentity || grantedAtEpochMs == null || grantedAtEpochMs > nowEpochMs) return false
        if (expiresAtEpochMs != null && nowEpochMs >= expiresAtEpochMs) return false
        return true
    }
}

data class TtsVoiceSample(
    val id: String,
    /** App-private content URI or app-managed document URI; never a remote URL. */
    val localUri: String,
    val durationMs: Long,
    val sampleRateHz: Int,
    val channelCount: Int,
    val languageTag: String,
    val quality: TtsVoiceSampleQuality,
    val sha256: String?
) {
    init {
        require(id.isNotBlank())
        require(localUri.startsWith("content://") || localUri.startsWith("file://"))
        require(durationMs > 0)
        require(sampleRateHz >= 8_000)
        require(channelCount in 1..2)
        require(languageTag.isNotBlank())
        require(sha256 == null || sha256.matches(Regex("(?i)[a-f0-9]{64}")))
    }
}

data class TtsVoiceProfile(
    val id: String,
    val displayName: String,
    val consent: TtsVoiceConsent,
    val samples: List<TtsVoiceSample>,
    val adaptationMode: TtsVoiceAdaptationMode,
    /** Opaque reference to encrypted, app-private speaker embedding, if generated. */
    val encryptedEmbeddingReference: String?,
    val modelId: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    init {
        require(id.isNotBlank())
        require(displayName.isNotBlank())
        require(samples.map { it.id }.distinct().size == samples.size)
        require(createdAtEpochMs > 0 && updatedAtEpochMs >= createdAtEpochMs)
    }
}

sealed class TtsVoiceProfileValidation {
    data object Allowed : TtsVoiceProfileValidation()
    data class Denied(val reason: Reason) : TtsVoiceProfileValidation()

    enum class Reason {
        CONSENT_MISSING_OR_REVOKED,
        CONSENT_EXPIRED_OR_NOT_YET_VALID,
        SCOPE_NOT_AUTHORIZED,
        NO_ACCEPTABLE_SAMPLES,
        REMOTE_SAMPLE_REFERENCE,
        ADAPTATION_ARTIFACT_MISSING
    }
}

object TtsVoiceProfilePolicy {
    fun validate(
        profile: TtsVoiceProfile,
        scope: TtsVoiceUsageScope,
        nowEpochMs: Long
    ): TtsVoiceProfileValidation {
        if (profile.consent.status != TtsVoiceConsentStatus.GRANTED) {
            return TtsVoiceProfileValidation.Denied(
                TtsVoiceProfileValidation.Reason.CONSENT_MISSING_OR_REVOKED
            )
        }
        if (profile.consent.expiresAtEpochMs?.let { nowEpochMs >= it } == true ||
            profile.consent.grantedAtEpochMs?.let { it > nowEpochMs } == true
        ) {
            return TtsVoiceProfileValidation.Denied(
                TtsVoiceProfileValidation.Reason.CONSENT_EXPIRED_OR_NOT_YET_VALID
            )
        }
        if (!profile.consent.allows(scope, nowEpochMs)) {
            return TtsVoiceProfileValidation.Denied(
                TtsVoiceProfileValidation.Reason.SCOPE_NOT_AUTHORIZED
            )
        }
        if (profile.samples.isEmpty() || profile.samples.none {
                it.quality == TtsVoiceSampleQuality.ACCEPTABLE
            }
        ) {
            return TtsVoiceProfileValidation.Denied(
                TtsVoiceProfileValidation.Reason.NO_ACCEPTABLE_SAMPLES
            )
        }
        if (profile.samples.any {
                !(it.localUri.startsWith("content://") || it.localUri.startsWith("file://"))
            }
        ) {
            return TtsVoiceProfileValidation.Denied(
                TtsVoiceProfileValidation.Reason.REMOTE_SAMPLE_REFERENCE
            )
        }
        if (profile.adaptationMode != TtsVoiceAdaptationMode.ZERO_SHOT_REFERENCE &&
            profile.encryptedEmbeddingReference.isNullOrBlank() &&
            profile.adaptationMode != TtsVoiceAdaptationMode.FULL_FINE_TUNING
        ) {
            return TtsVoiceProfileValidation.Denied(
                TtsVoiceProfileValidation.Reason.ADAPTATION_ARTIFACT_MISSING
            )
        }
        return TtsVoiceProfileValidation.Allowed
    }
}
