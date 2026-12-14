// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DecorativePreviewReplayTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun repeatedClicksProduceNewRequestsAndComplete() {
        val state = DecorativeReplayState()
        composeRule.setContent {
            MaterialTheme { DecorativePreviewReplay(true, state) }
        }
        repeat(10) { index ->
            composeRule.runOnIdle { state.replay() }
            composeRule.runOnIdle {
                assertEquals(index + 1L, state.request)
                assertEquals(1f, state.progress.value, 0.001f)
            }
        }
    }

    @Test fun restrictionCancelsAndDoesNotReplayOldRequest() {
        val state = DecorativeReplayState()
        val allowed = mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme { DecorativePreviewReplay(allowed.value, state) }
        }
        composeRule.runOnIdle { state.replay() }
        composeRule.runOnIdle { allowed.value = false }
        composeRule.runOnIdle {
            assertEquals(0f, state.progress.value, 0.001f)
            allowed.value = true
        }
        composeRule.runOnIdle {
            assertEquals(1L, state.request)
            assertEquals(0f, state.progress.value, 0.001f)
        }
        composeRule.runOnIdle { state.replay() }
        composeRule.runOnIdle {
            assertEquals(2L, state.request)
            assertEquals(1f, state.progress.value, 0.001f)
        }
    }

    @Test fun singleControlEnablesAndDisablesExistingMotion() {
        val active = mutableStateOf(false)
        var toggleCalls = 0
        composeRule.setContent {
            MaterialTheme {
                PreviewMotionControls(active.value, true, {
                    toggleCalls++
                    active.value = !active.value
                })
            }
        }
        composeRule.onAllNodesWithText("Animuj").assertCountEquals(1)
        composeRule.onNodeWithText("Animuj").performClick()
        composeRule.onAllNodesWithText("Animuj").assertCountEquals(0)
        composeRule.onAllNodesWithText("Wyłącz animację").assertCountEquals(1)
        composeRule.onNodeWithText("Wyłącz animację").performClick()
        composeRule.onAllNodesWithText("Animuj").assertCountEquals(1)
        composeRule.runOnIdle { assertEquals(2, toggleCalls) }
    }
}
