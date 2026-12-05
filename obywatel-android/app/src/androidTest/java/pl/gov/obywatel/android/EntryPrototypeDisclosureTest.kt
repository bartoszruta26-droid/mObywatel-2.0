// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class EntryPrototypeDisclosureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun welcomeAndLocalLoginIdentifyAppWithoutCollectingCredentials() {
        composeRule.onNodeWithText("niezależny prototyp").assertIsDisplayed()
        composeRule.onNodeWithText("Nie jest aplikacją rządową ani usługą COI.").assertIsDisplayed()
        composeRule.onNodeWithText("Kontynuuj").performClick()
        composeRule.onNodeWithText("Logowanie lokalne").assertIsDisplayed()
        composeRule.onNodeWithText("Wróć").assertIsDisplayed()
        composeRule.onNodeWithText("Hasło", substring = false).assertDoesNotExist()
        composeRule.onNodeWithText("Wróć").performClick()
        composeRule.onNodeWithText("Dzień dobry!").assertIsDisplayed()
        composeRule.onNodeWithText("Zaloguj się do aplikacji").assertIsDisplayed()
    }
}
