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

    private fun show(enabled: Boolean, sensorActive: Boolean) {
        val active = mutableStateOf(enabled)
        composeRule.setContent {
            MaterialTheme {
                PreviewMotionControls(active.value, sensorActive, { active.value = !active.value })
            }
        }
    }

    @Test fun disabledMotionHasAccessibleState() {
        show(false, false)
        composeRule.onNodeWithText("Włącz ruch podglądu").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Animacja wyłączona"))
    }

    @Test fun enabledMotionHasAccessibleState() {
        show(true, true)
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Animacja włączona"))
    }

    @Test fun toggleCanEnableAndDisableMotion() {
        show(false, true)
        composeRule.onNodeWithText("Włącz ruch podglądu").performClick()
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Włącz ruch podglądu").assertIsDisplayed()
    }

    @Test fun sensorlessModeShowsAccessibleNotice() {
        show(true, false)
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test fun noSensorNoticeWhenMotionDisabled() {
        show(false, false)
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }

    @Test fun noSensorNoticeWhenSensorIsAvailable() {
        show(true, true)
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }

    @Test fun sensorAvailabilityChangeUpdatesNotice() {
        val active = mutableStateOf(false)
        composeRule.setContent {
            MaterialTheme { PreviewMotionControls(true, active.value, {}) }
        }
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertIsDisplayed()
        composeRule.runOnIdle { active.value = true }
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }
}
