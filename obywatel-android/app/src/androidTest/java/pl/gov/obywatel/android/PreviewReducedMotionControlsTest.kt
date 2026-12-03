// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

class PreviewReducedMotionControlsTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun systemDisabledMotionShowsDisabledControlAndExplanation() {
        composeRule.setContent {
            MaterialTheme { PreviewMotionControls(false, PreviewSensorState.UNAVAILABLE, {}, motionAllowed = false) }
        }
        composeRule.onNodeWithText("Animuj").assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Animacja niedostępna"))
        composeRule.onNodeWithText("Animacje wyłączone w ustawieniach systemu").assertIsDisplayed()
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }

    @Test fun restoringPreferenceRestoresControlWithoutClaimingActiveMotion() {
        val allowed = mutableStateOf(false)
        composeRule.setContent {
            MaterialTheme { PreviewMotionControls(false, PreviewSensorState.UNAVAILABLE, {}, motionAllowed = allowed.value) }
        }
        composeRule.runOnIdle { allowed.value = true }
        composeRule.onNodeWithText("Animuj").assertIsEnabled()
        composeRule.onNodeWithText("Animacje wyłączone w ustawieniach systemu").assertDoesNotExist()
    }
}
