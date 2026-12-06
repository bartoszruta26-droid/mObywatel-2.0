// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

/**
 * A complete, deterministic reading plan assembled from text classification,
 * Polish normalization and prosody analysis. Classification never rewrites text.
 */
data class TtsReadingPlan(
    val classification: TtsTextClassification,
    val normalization: TtsTextNormalizationResult,
    val effectiveProsodyProfile: TtsProsodyProfile,
    val effectiveDeliveryMode: TtsDeliveryMode,
    val usedManualProfileOverride: Boolean,
    val usedManualDeliveryOverride: Boolean
) {
    init {
        require(normalization.prosodyPlan.normalizedTextLengthUtf16 == normalization.text.length)
        require(normalization.prosodyPlan.sourceLengthUtf16 == normalization.sourceLengthUtf16)
    }
}

/**
 * Coordinates the existing AI/TTS domain stages without requiring a model runtime.
 *
 * The genre classifier proposes a conservative profile. Explicit user choices
 * take precedence. A future local language model may enrich the classification,
 * but its result must be validated before it reaches this planner.
 */
object TtsReadingPlanner {
    fun plan(
        source: String,
        prosodyProfileOverride: TtsProsodyProfile? = null,
        deliveryModeOverride: TtsDeliveryMode? = null
    ): TtsReadingPlan {
        val classification = TtsTextGenreClassifier.classify(source)
        val profile = prosodyProfileOverride ?: classification.prosodyProfile
        val delivery = deliveryModeOverride ?: classification.deliveryMode
        val normalization = TtsPolishTextNormalizer.normalize(source, profile)

        return TtsReadingPlan(
            classification = classification,
            normalization = normalization,
            effectiveProsodyProfile = profile,
            effectiveDeliveryMode = delivery,
            usedManualProfileOverride = prosodyProfileOverride != null,
            usedManualDeliveryOverride = deliveryModeOverride != null
        )
    }
}
