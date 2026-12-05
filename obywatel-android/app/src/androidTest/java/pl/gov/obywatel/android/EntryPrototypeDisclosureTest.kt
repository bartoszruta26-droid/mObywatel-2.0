// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.KeyguardManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test

class EntryPrototypeDisclosureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun entryExplainsIndependentStatusAndUsesOnlySystemCredentialPrompt() {
        composeRule.onNodeWithText("aplikacja niezależna").assertIsDisplayed()
        val context = composeRule.activity
        val deviceSecure = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        composeRule.onNodeWithText(if (deviceSecure) "Zaloguj się" else "Kontynuuj").performClick()
        composeRule.onNodeWithText("Dostęp do aplikacji").assertIsDisplayed()
        val keyguard = composeRule.activity.getSystemService(KeyguardManager::class.java)
        val message = if (keyguard?.isDeviceSecure == true) {
            "Potwierdź dostęp w systemowym oknie blokady Androida."
        } else {
            "Brak blokady urządzenia — dostęp nie jest uwierzytelniany."
        }
        composeRule.onNodeWithText(message).assertIsDisplayed()
        composeRule.onNodeWithText("Tryb demonstracyjny").assertDoesNotExist()
        composeRule.onNodeWithText("aplikacja niezależna").assertIsDisplayed()
        composeRule.onNodeWithText("Hasło", substring = false).assertDoesNotExist()
    }
    @Test
    fun recreatedActivityDoesNotRestoreUnlockedStage() {
        val keyguard = composeRule.activity.getSystemService(KeyguardManager::class.java)
        // The emulator has no PIN. Secure-device prompts are owned by Android
        // and must be exercised separately without injecting credentials.
        assumeFalse(keyguard == null || keyguard.isDeviceSecure)
        composeRule.onNodeWithText("Kontynuuj").performClick()
        composeRule.onNodeWithText("Dostęp do aplikacji").assertIsDisplayed()
        composeRule.onNodeWithText("Kontynuuj").performClick()
        composeRule.onNodeWithText("Dostęp do aplikacji").assertDoesNotExist()
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithText("Dzień dobry!").assertIsDisplayed()
    }

}
