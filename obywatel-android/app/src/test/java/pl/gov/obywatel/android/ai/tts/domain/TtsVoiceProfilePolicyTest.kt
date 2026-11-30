// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsVoiceProfilePolicyTest {
    private val now = 1_800_000_000_000L

    private fun profile(
        status: TtsVoiceConsentStatus = TtsVoiceConsentStatus.GRANTED,
        scopes: Set<TtsVoiceUsageScope> = setOf(TtsVoiceUsageScope.PERSONAL_SYNTHESIS),
        expiresAt: Long? = null,
        sampleQuality: TtsVoiceSampleQuality = TtsVoiceSampleQuality.ACCEPTABLE,
        sampleUri: String = "content://app.private/voice/sample-1"
    ) = TtsVoiceProfile(
        id = "voice-1",
        displayName = "Mój głos",
        consent = TtsVoiceConsent(
            status = status,
            scopes = scopes,
            grantedAtEpochMs = now - 1_000,
            expiresAtEpochMs = expiresAt,
            evidenceReference = "consent-record-1",
            speakerConfirmedIdentity = true
        ),
        samples = listOf(
            TtsVoiceSample(
                id = "sample-1",
                localUri = sampleUri,
                durationMs = 12_000,
                sampleRateHz = 24_000,
                channelCount = 1,
                languageTag = "pl-PL",
                quality = sampleQuality,
                sha256 = "a".repeat(64)
            )
        ),
        adaptationMode = TtsVoiceAdaptationMode.ZERO_SHOT_REFERENCE,
        encryptedAdaptationArtifactReference = null,
        modelId = "model-not-yet-selected",
        createdAtEpochMs = now - 1_000,
        updatedAtEpochMs = now
    )

    @Test
    fun permitsPersonalSynthesisOnlyWithExplicitMatchingConsent() {
        assertEquals(
            TtsVoiceProfileValidation.Allowed,
            TtsVoiceProfilePolicy.validate(profile(), TtsVoiceUsageScope.PERSONAL_SYNTHESIS, now)
        )
        assertTrue(
            TtsVoiceProfilePolicy.validate(profile(), TtsVoiceUsageScope.COMMERCIAL_USE, now)
                is TtsVoiceProfileValidation.Denied
        )
    }

    @Test
    fun rejectsMissingOrRevokedConsent() {
        val result = TtsVoiceProfilePolicy.validate(
            profile(status = TtsVoiceConsentStatus.REVOKED),
            TtsVoiceUsageScope.PERSONAL_SYNTHESIS,
            now
        )
        assertEquals(
            TtsVoiceProfileValidation.Reason.CONSENT_MISSING_OR_REVOKED,
            (result as TtsVoiceProfileValidation.Denied).reason
        )
    }

    @Test
    fun rejectsExpiredConsent() {
        val result = TtsVoiceProfilePolicy.validate(
            profile(expiresAt = now - 1),
            TtsVoiceUsageScope.PERSONAL_SYNTHESIS,
            now
        )
        assertEquals(
            TtsVoiceProfileValidation.Reason.CONSENT_EXPIRED_OR_NOT_YET_VALID,
            (result as TtsVoiceProfileValidation.Denied).reason
        )
    }

    @Test
    fun rejectsPoorQualitySamples() {
        val result = TtsVoiceProfilePolicy.validate(
            profile(sampleQuality = TtsVoiceSampleQuality.NEEDS_REVIEW),
            TtsVoiceUsageScope.PERSONAL_SYNTHESIS,
            now
        )
        assertEquals(
            TtsVoiceProfileValidation.Reason.NO_ACCEPTABLE_SAMPLES,
            (result as TtsVoiceProfileValidation.Denied).reason
        )
    }

    @Test
    fun rejectsRemoteSampleUrlsAtProfileConstruction() {
        try {
            profile(sampleUri = "https://example.invalid/audio.wav")
            throw AssertionError("Remote sample URLs must be rejected")
        } catch (_: IllegalArgumentException) {
            // Remote audio references are rejected before entering the domain model.
        }
    }
}
