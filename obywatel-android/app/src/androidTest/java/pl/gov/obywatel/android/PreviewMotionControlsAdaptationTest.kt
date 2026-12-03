// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test

class PreviewMotionControlsAdaptationTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun enlargedFontKeepsMotionToggleAndNoticeVisible() {
        val enabled = mutableStateOf(false)
        composeRule.setContent {
            MaterialTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Box(Modifier.width(220.dp)) {
                        PreviewMotionControls(enabled.value, PreviewSensorState.UNAVAILABLE, { enabled.value = !enabled.value })
                    }
                }
            }
        }
        composeRule.onNodeWithText("Animuj").assertIsDisplayed().assertHasClickAction().performClick()
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed().assertHasClickAction()
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertIsDisplayed()
    }

    @Test fun narrowLayoutPreservesInteractiveToggle() {
        val enabled = mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.width(180.dp)) {
                    PreviewMotionControls(enabled.value, PreviewSensorState.UNAVAILABLE, { enabled.value = !enabled.value })
                }
            }
        }
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Animuj").assertIsDisplayed()
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
    }

    @Test fun switchingThemePreservesAccessibleMotionState() {
        val dark = mutableStateOf(false)
        val enabled = mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme(colorScheme = if (dark.value) darkColorScheme() else lightColorScheme()) {
                PreviewMotionControls(enabled.value, PreviewSensorState.UNAVAILABLE, { enabled.value = !enabled.value })
            }
        }
        composeRule.runOnIdle { dark.value = true }
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Animacja włączona"))
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertIsDisplayed()
        composeRule.runOnIdle { dark.value = false }
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Animuj").assertIsDisplayed()
    }

    @Test fun repeatedToggleKeepsNoticeSynchronized() {
        val enabled = mutableStateOf(false)
        composeRule.setContent {
            MaterialTheme {
                PreviewMotionControls(enabled.value, PreviewSensorState.UNAVAILABLE, { enabled.value = !enabled.value })
            }
        }
        repeat(5) {
            composeRule.onNodeWithText("Animuj").performClick()
            composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertIsDisplayed()
            composeRule.onNodeWithText("Wyłącz animację").performClick()
            composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertDoesNotExist()
        }
    }

    @Test fun resizedContainerKeepsMotionState() {
        val wide = mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.width(if (wide.value) 300.dp else 180.dp)) {
                    PreviewMotionControls(true, PreviewSensorState.UNAVAILABLE, {})
                }
            }
        }
        composeRule.runOnIdle { wide.value = false }
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed()
        composeRule.onNodeWithText("Podgląd bez czujnika ruchu").assertIsDisplayed()
        composeRule.runOnIdle { wide.value = true }
        composeRule.onNodeWithText("Wyłącz animację").assertIsDisplayed()
    }
}
