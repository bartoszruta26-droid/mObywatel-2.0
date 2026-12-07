// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsReadingPlannerTest {
    @Test
    fun detectsMedicalTextAndUsesMedicalProsodyForNormalization() {
        val plan = TtsReadingPlanner.plan("Pacjent otrzymuje dawkę 5 mg. Należy obserwować objawy.")

        assertTrue(plan.classification.genres.any { it.genre == TtsTextGenre.MEDICAL })
        assertEquals(TtsProsodyProfile.MEDICAL, plan.effectiveProsodyProfile)
        assertEquals(TtsDeliveryMode.CLINICAL_CLEAR, plan.effectiveDeliveryMode)
        assertTrue(plan.normalization.prosodyPlan.segments.any {
            it.rate == TtsSpeechRate.SLOW
        })
        assertFalse(plan.usedManualProfileOverride)
    }

    @Test
    fun preservesMultipleGenresAndUsesConservativePrimaryProfile() {
        val plan = TtsReadingPlanner.plan(
            "Prezydent przedstawia orędzie. Art. 5 ust. 2 określa podstawę prawną."
        )

        assertTrue(plan.classification.genres.any { it.genre == TtsTextGenre.STATE_OFFICIAL })
        assertTrue(plan.classification.genres.any { it.genre == TtsTextGenre.LEGAL_NORMATIVE })
        assertEquals(TtsProsodyProfile.LEGAL, plan.effectiveProsodyProfile)
    }

    @Test
    fun explicitUserOverridesTakePrecedenceOverAutomaticClassification() {
        val plan = TtsReadingPlanner.plan(
            source = "Pacjent otrzymuje dawkę 5 mg.",
            prosodyProfileOverride = TtsProsodyProfile.EDUCATIONAL,
            deliveryModeOverride = TtsDeliveryMode.INSTRUCTIONAL
        )

        assertEquals(TtsProsodyProfile.EDUCATIONAL, plan.effectiveProsodyProfile)
        assertEquals(TtsDeliveryMode.INSTRUCTIONAL, plan.effectiveDeliveryMode)
        assertTrue(plan.usedManualProfileOverride)
        assertTrue(plan.usedManualDeliveryOverride)
    }

    @Test
    fun unknownTextFallsBackToNeutralGeneralReading() {
        val plan = TtsReadingPlanner.plan("Ciąg bez charakterystycznych znaczników.")

        assertEquals(null, plan.classification.primaryGenre)
        assertEquals(TtsProsodyProfile.GENERAL, plan.effectiveProsodyProfile)
        assertEquals(TtsDeliveryMode.NEUTRAL, plan.effectiveDeliveryMode)
        assertTrue(plan.classification.requiresHumanConfirmation)
    }

    @Test
    fun emptyTextProducesDimensionallyValidPlan() {
        val plan = TtsReadingPlanner.plan("")

        assertTrue(plan.normalization.text.isEmpty())
        assertTrue(plan.normalization.prosodyPlan.segments.isEmpty())
        assertEquals(0, plan.normalization.prosodyPlan.sourceLengthUtf16)
    }
}
