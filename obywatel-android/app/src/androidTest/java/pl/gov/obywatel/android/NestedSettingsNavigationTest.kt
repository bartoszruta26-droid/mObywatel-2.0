// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class NestedSettingsNavigationTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun nextcloudModuleExpandsWithoutReplacingModuleList() {
        val modules = NextcloudModule.entries
        val first = modules.first { it == NextcloudModule.FILES }
        val second = modules.first { it == NextcloudModule.NOTES }
        composeRule.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    NextcloudSettingsScreen(embedded = true, onBack = {})
                }
            }
        }
        composeRule.onNodeWithText("Moduły Nextcloud").performScrollTo().performClick()
        composeRule.onNodeWithTag("nextcloud-module-${first.name}").performScrollTo().performClick()
        composeRule.onNodeWithTag("nextcloud-detail-${first.name}").assertExists()
        composeRule.onNodeWithTag("nextcloud-module-${second.name}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("nextcloud-module-${second.name}").performClick()
        composeRule.onNodeWithTag("nextcloud-detail-${first.name}").assertDoesNotExist()
        composeRule.onNodeWithTag("nextcloud-detail-${second.name}").assertExists()
        composeRule.onNodeWithTag("nextcloud-module-${second.name}").performScrollTo().performClick()
        composeRule.onNodeWithTag("nextcloud-detail-${second.name}").assertDoesNotExist()
    }

    @Test fun tileMotionSettingTogglesFromWholeRow() {
        var appearance by mutableStateOf(ApplicationAppearance(documentTileMotionEnabled = true))
        var changes = 0
        composeRule.setContent {
            MaterialTheme {
                ApplicationAppearanceSettingsScreen(appearance, { appearance = it; changes++ },
                    documentCardStyle = "large", onDocumentCardStyleChange = {}, onBack = {})
            }
        }
        composeRule.onNodeWithText("Animacja kafelków dokumentów").performScrollTo().performClick()
        composeRule.onNodeWithTag("appearance-tile-motion-toggle").performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithTag("appearance-tile-motion-toggle").assertIsOff().performClick()
        composeRule.onNodeWithTag("appearance-tile-motion-toggle").assertIsOn()
        composeRule.runOnIdle { org.junit.Assert.assertEquals(2, changes) }
    }

    @Test fun embeddedAiToolUsesParentScroll() {
        composeRule.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AiToolScreen(AiToolEntry.TTS, onBack = {}, embedded = true)
                }
            }
        }
        composeRule.onNodeWithText("Tekst do przeczytania").performScrollTo().performTextInput("Próba")
        composeRule.onNodeWithText("Przygotuj tekst do czytania").performScrollTo().performClick()
        // TtsReadingPlanner runs on Dispatchers.Default outside the Compose test clock.
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Tekst po normalizacji").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Tekst po normalizacji").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("‹ Powrót do ustawień").assertDoesNotExist()
    }
}
