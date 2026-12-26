// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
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

class AndroidIntegrationPlanNavigationTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun capabilityTileOpensPreparationScreenAndReturns() {
        val section = AndroidIntegrationPlan.pending.first()
        val entry = section.capabilities.first()
        composeRule.setContent {
            MaterialTheme {
                var selected by remember { mutableStateOf<String?>(null) }
                val capability = AndroidIntegrationPlan.findCapability(selected)
                if (capability == null) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        AndroidIntegrationPlanSection { selected = it }
                    }
                } else {
                    AndroidIntegrationPreparationScreen(capability) { selected = null }
                }
            }
        }
        composeRule.onNodeWithText("Integracja z Androidem — w przygotowaniu").performClick()
        composeRule.onNodeWithText(section.title).performScrollTo().performClick()
        composeRule.onNodeWithTag("android-integration-share_single").assertDoesNotExist()
        composeRule.onNodeWithTag("android-integration-${entry.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("android-integration-preparation").assertIsDisplayed()
        composeRule.onNodeWithText(entry.title).assertIsDisplayed()
        composeRule.onNodeWithText("W przygotowaniu").assertIsDisplayed()
        composeRule.onNodeWithText("Zadanie: ${entry.parentId}").assertIsDisplayed()
        composeRule.onNodeWithTag("android-integration-back").performClick()
        composeRule.onNodeWithText("Integracja z Androidem — w przygotowaniu").assertIsDisplayed()
        composeRule.onNodeWithTag("android-integration-preparation").assertDoesNotExist()
    }

    @Test fun inlineCapabilityDetailsKeepCatalogAndSearchAvailable() {
        val section = AndroidIntegrationPlan.pending.first()
        val entry = section.capabilities.first()
        composeRule.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AndroidIntegrationPlanSection(inlineDetails = true)
                }
            }
        }
        composeRule.onNodeWithText("Integracja z Androidem — w przygotowaniu").performClick()
        composeRule.onNodeWithText(section.title).performScrollTo().performClick()
        composeRule.onNodeWithTag("android-integration-share_single").assertDoesNotExist()
        composeRule.onNodeWithTag("android-integration-${entry.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("android-integration-preparation").assertExists()
        composeRule.onNodeWithTag("android-integration-search").assertExists()
        composeRule.onNodeWithTag("android-integration-back").assertDoesNotExist()
        composeRule.onNodeWithTag("android-integration-share_single").assertDoesNotExist()
        composeRule.onNodeWithTag("android-integration-${entry.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("android-integration-preparation").assertDoesNotExist()
    }
}
