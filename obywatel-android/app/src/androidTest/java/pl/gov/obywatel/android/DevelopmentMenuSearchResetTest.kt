// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

/** Only the inert informational catalog, without launching any integration. */
class DevelopmentMenuSearchResetTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun clearUnmatchedSearchRestoresCatalogCountAndRemovesEmptyMessage() {
        val total = DevelopmentMenuPlan.sections.sumOf { it.entries.size }
        composeRule.setContent { MaterialTheme { DevelopmentMenuScreen(onBack = {}) } }
        composeRule.onNodeWithText("Pozycje: $total / $total").assertIsDisplayed()

        composeRule.onNodeWithTag("development-menu-search")
            .performTextInput("nieistniejacy-test-999")
        composeRule.onNodeWithText("Pozycje: 0 / $total").assertIsDisplayed()
        composeRule.onNodeWithText("Nie znaleziono funkcji.").assertIsDisplayed()

        composeRule.onNodeWithText("Wyczyść").performClick()
        composeRule.onNodeWithTag("development-menu-search").assertExists()
        composeRule.onNodeWithText("Pozycje: $total / $total").assertIsDisplayed()
        composeRule.onNodeWithText("Nie znaleziono funkcji.").assertDoesNotExist()
        composeRule.onNodeWithText("Wyczyść").assertDoesNotExist()
    }
}
