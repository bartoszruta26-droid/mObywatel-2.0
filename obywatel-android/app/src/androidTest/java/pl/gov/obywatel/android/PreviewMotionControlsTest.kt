// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class PreviewMotionControlsTest {
    @get:Rule val composeRule = createComposeRule()

    private fun show(enabled: Boolean, sensorState: PreviewSensorState) {
        val active = mutableStateOf(enabled)
        composeRule.setContent {
            MaterialTheme {
                PreviewMotionControls(active.value, sensorState, { active.value = !active.value })
            }
        }
    }

    @Test fun disabledMotionHasAccessibleState() {
        show(false, PreviewSensorState.UNAVAILABLE)
        composeRule.onNodeWithText("Animuj").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Animacja wyłączona"))
    }

    @Test fun enabledMotionHasAccessibleState() {
        show(true, PreviewSensorState.RECEIVING)
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Animacja włączona"))
    }

    @Test fun toggleCanEnableAndDisableMotion() {
        show(false, PreviewSensorState.RECEIVING)
        composeRule.onNodeWithText("Animuj").performClick()
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Animuj").assertIsDisplayed()
    }

    @Test fun sensorlessModeShowsAccessibleNotice() {
        show(true, PreviewSensorState.UNAVAILABLE)
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test fun noSensorNoticeWhenMotionDisabled() {
        show(false, PreviewSensorState.UNAVAILABLE)
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }

    @Test fun noSensorNoticeWhenSensorIsAvailable() {
        show(true, PreviewSensorState.RECEIVING)
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }

    @Test fun sensorAvailabilityChangeUpdatesNotice() {
        val active = mutableStateOf(PreviewSensorState.UNAVAILABLE)
        composeRule.setContent {
            MaterialTheme { PreviewMotionControls(true, active.value, {}) }
        }
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertIsDisplayed()
        composeRule.runOnIdle { active.value = PreviewSensorState.RECEIVING }
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }
    @Test fun pendingSensorShowsWaitingInsteadOfUnavailableBanner() {
        val delivery = mutableStateOf(PreviewSensorState.AWAITING_SAMPLE)
        composeRule.setContent {
            MaterialTheme { PreviewMotionControls(true, delivery.value, {}) }
        }

        composeRule.onNodeWithText("Oczekiwanie na dane czujnika ruchu").assertIsDisplayed()
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
        composeRule.runOnIdle { delivery.value = PreviewSensorState.RECEIVING }
        composeRule.onNodeWithText("Oczekiwanie na dane czujnika ruchu").assertDoesNotExist()
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
        composeRule.onNodeWithText("Czujnik ruchu przesyła dane").assertDoesNotExist()
    }

    @Test fun reducedMotionDoesNotShowAStaleWaitingMessage() {
        composeRule.setContent {
            MaterialTheme {
                PreviewMotionControls(
                    animationEnabled = false,
                    sensorState = PreviewSensorState.AWAITING_SAMPLE,
                    onToggle = {},
                    motionAllowed = false
                )
            }
        }

        composeRule.onNodeWithText("Animacje wyłączone w ustawieniach systemu").assertIsDisplayed()
        composeRule.onNodeWithText("Oczekiwanie na dane czujnika ruchu").assertDoesNotExist()
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }

    @Test fun delayedSensorNoticeChangesToPoliteRecoveryWhenDataArrives() {
        val delivery = mutableStateOf(PreviewSensorState.AWAITING_SAMPLE)
        val requested = mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme { PreviewMotionControls(requested.value, delivery.value, {}) }
        }

        composeRule.runOnIdle { delivery.value = PreviewSensorState.DELAYED }
        val notice = "Czujnik ruchu nie przesłał jeszcze danych"
        composeRule.onNodeWithText(notice).assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule.onNodeWithText("Oczekiwanie na dane czujnika ruchu").assertDoesNotExist()
        val warningNodeId = composeRule.onNodeWithText(notice).fetchSemanticsNode().id
        composeRule.runOnIdle { delivery.value = PreviewSensorState.RECEIVING }
        composeRule.onNodeWithText(notice).assertDoesNotExist()
        val recoveryNode = composeRule.onNodeWithText("Czujnik ruchu przesyła dane").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        org.junit.Assert.assertEquals(warningNodeId, recoveryNode.fetchSemanticsNode().id)
        composeRule.runOnIdle {
            requested.value = false
            delivery.value = PreviewSensorState.DELAYED
        }
        composeRule.onNodeWithText(notice).assertDoesNotExist()
        composeRule.onNodeWithText("Czujnik ruchu przesyła dane").assertDoesNotExist()
    }

    @Test fun interruptedSensorNoticeAndRecoveryUseTheSamePoliteRegion() {
        val delivery = mutableStateOf(PreviewSensorState.RECEIVING)
        val allowed = mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme { PreviewMotionControls(true, delivery.value, {}, motionAllowed = allowed.value) }
        }
        val notice = "Dopływ danych z czujnika ruchu został przerwany"
        composeRule.onNodeWithText(notice).assertDoesNotExist()
        composeRule.runOnIdle { delivery.value = PreviewSensorState.INTERRUPTED }
        composeRule.onNodeWithText(notice).assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        val warningNodeId = composeRule.onNodeWithText(notice).fetchSemanticsNode().id
        composeRule.runOnIdle { delivery.value = PreviewSensorState.RECEIVING }
        composeRule.onNodeWithText(notice).assertDoesNotExist()
        val recoveryNode = composeRule.onNodeWithText("Czujnik ruchu przesyła dane").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        org.junit.Assert.assertEquals(warningNodeId, recoveryNode.fetchSemanticsNode().id)
        composeRule.runOnIdle {
            delivery.value = PreviewSensorState.INTERRUPTED
            allowed.value = false
        }
        composeRule.onNodeWithText(notice).assertDoesNotExist()
        composeRule.onNodeWithText("Animacje wyłączone w ustawieniach systemu").assertIsDisplayed()
        composeRule.onNodeWithText("Czujnik ruchu przesyła dane").assertDoesNotExist()
        composeRule.runOnIdle {
            delivery.value = PreviewSensorState.RECEIVING
            allowed.value = true
        }
        composeRule.onNodeWithText("Czujnik ruchu przesyła dane").assertDoesNotExist()
    }
}
