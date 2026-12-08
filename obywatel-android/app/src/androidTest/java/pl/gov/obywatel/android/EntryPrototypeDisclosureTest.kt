// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class EntryPrototypeDisclosureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun entryExplainsIndependentStatusAndOptionalAppPin() {
        assumeTrue(LocalAccessCredentialStore.mode(composeRule.activity) == null)
        composeRule.onNodeWithText("aplikacja niezależna").assertIsDisplayed()
        composeRule.onNodeWithText("Kontynuuj").performClick()
        composeRule.onNodeWithText("Dostęp do aplikacji").assertIsDisplayed()
        composeRule.onNodeWithText("Nie ustawiono PIN-u aplikacji. Możesz kontynuować bez PIN-u.").assertIsDisplayed()
        composeRule.onNodeWithText("Tryb demonstracyjny").assertDoesNotExist()
        composeRule.onNodeWithText("aplikacja niezależna").assertIsDisplayed()
        composeRule.onNodeWithText("PIN aplikacji", substring = false).assertDoesNotExist()
        composeRule.onNodeWithText("Hasło aplikacji", substring = false).assertDoesNotExist()
    }

    @Test
    fun configuredAppPinRejectsWrongSecretAndAllowsCorrectSecret() {
        val context = composeRule.activity.applicationContext
        assumeTrue(LocalAccessCredentialStore.mode(context) == null)
        val pin = "123456".toCharArray()
        try {
            assertEquals(LocalAccessResult.SUCCESS, LocalAccessCredentialStore.configure(context, LocalAccessMode.PIN, pin, null))
            composeRule.activityRule.scenario.recreate()
            composeRule.onNodeWithText("Zaloguj się", substring = false).performClick()
            composeRule.onNodeWithText("Wpisz PIN").assertIsDisplayed()
            composeRule.onNodeWithText("PIN aplikacji", substring = false).performTextInput("654321")
            composeRule.onNodeWithText("Zaloguj się", substring = false).performClick()
            composeRule.waitUntil(15_000) {
                runCatching { composeRule.onNodeWithText("Niepoprawny PIN lub hasło.").assertIsDisplayed() }.isSuccess
            }
            composeRule.onNodeWithText("PIN aplikacji", substring = false).performTextInput("123456")
            composeRule.onNodeWithText("Zaloguj się", substring = false).performClick()
            composeRule.waitUntil(15_000) {
                runCatching { composeRule.onNodeWithText("Wpisz PIN").assertDoesNotExist() }.isSuccess
            }
        } finally {
            LocalAccessCredentialStore.disable(context, pin)
            pin.fill('\u0000')
        }
    }

    @Test
    fun recreatedActivityDoesNotRestoreUnlockedStage() {
        assumeTrue(LocalAccessCredentialStore.mode(composeRule.activity) == null)
        // Continuous sensor motion is unrelated to the lock-state regression.
        val context = composeRule.activity.applicationContext
        ApplicationAppearanceStore.save(context, ApplicationAppearanceStore.load(context).copy(documentTileMotionEnabled = false))
        check(!ApplicationAppearanceStore.load(context).documentTileMotionEnabled)
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithText("Kontynuuj").performClick()
        composeRule.onNodeWithText("Dostęp do aplikacji").assertIsDisplayed()
        composeRule.onNodeWithText("Kontynuuj").performClick()
        composeRule.onNodeWithText("Dostęp do aplikacji").assertDoesNotExist()
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithText("Dzień dobry!").assertIsDisplayed()
    }
}
