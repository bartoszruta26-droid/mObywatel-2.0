// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class DevelopmentMenuNavigationTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun searchExpandsAndCollapsesDetailWithoutLeavingFilteredList() {
        composeRule.setContent { MaterialTheme { DevelopmentMenuScreen(onBack = {}) } }
        composeRule.onNodeWithTag("development-menu-search").performTextInput("IMAP")
        composeRule.onNodeWithTag("development-menu-MENU-09-01").assertDoesNotExist()
        composeRule.onNodeWithTag("development-menu-MENU-09-17").performScrollTo().performClick()
        composeRule.onNodeWithTag("development-menu-detail").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Plan / do weryfikacji").assertIsDisplayed()
        composeRule.onNodeWithTag("development-menu-search").assertExists()
        composeRule.onNodeWithTag("development-menu-MENU-09-17").performScrollTo().performClick()
        composeRule.onNodeWithTag("development-menu-detail").assertDoesNotExist()
        composeRule.onNodeWithTag("development-menu-MENU-09-17").assertIsDisplayed()
    }
}
