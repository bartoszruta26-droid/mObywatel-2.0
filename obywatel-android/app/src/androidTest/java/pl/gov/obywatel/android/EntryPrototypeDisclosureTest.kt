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
    fun entryUsesCompactBrandAndShowsOptionalAppPin() {
        assumeTrue(LocalAccessCredentialStore.mode(composeRule.activity) == null)
        composeRule.onNodeWithText("aplikacja niezależna").assertDoesNotExist()
        composeRule.onNodeWithText("Kontynuuj").performClick()
        composeRule.onNodeWithText("Wpisz PIN").assertIsDisplayed()
        composeRule.onNodeWithText("PIN nie jest ustawiony. Pozostaw pole puste i zaloguj się.").assertIsDisplayed()
        composeRule.onNodeWithText("Tryb demonstracyjny").assertDoesNotExist()
        composeRule.onNodeWithText("aplikacja niezależna").assertDoesNotExist()
        composeRule.onNodeWithText("PIN aplikacji", substring = false).assertIsDisplayed()
        composeRule.onNodeWithText("Hasło aplikacji", substring = false).assertDoesNotExist()
    }

    @Test
    fun recoveryPlanLinkIsPresentOnBothEntryScreensAndOpensEmbeddedViewer() {
        assumeTrue(LocalAccessCredentialStore.mode(composeRule.activity) == null)
        composeRule.onNodeWithText(ENTRY_RECOVERY_PLAN_LABEL).assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Krajowy Plan Odbudowy • gov.pl").assertIsDisplayed()
        composeRule.onNodeWithText("Zamknij").performClick()
        composeRule.onNodeWithText("Kontynuuj").performClick()
        composeRule.onNodeWithText("Dostęp lokalny").assertDoesNotExist()
        composeRule.onNodeWithText(ENTRY_RECOVERY_PLAN_LABEL).assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Krajowy Plan Odbudowy • gov.pl").assertIsDisplayed()
        composeRule.onNodeWithText("Zamknij").performClick()
        composeRule.onNodeWithText("Wpisz PIN").assertIsDisplayed()
    }

    @Test
    fun recoveryPlanNavigationRejectsSpoofedHostsAndNonHttpsSchemes() {
        fun allowed(url: String) = isRecoveryPlanNavigationAllowed(android.net.Uri.parse(url))
        org.junit.Assert.assertTrue(allowed(ENTRY_RECOVERY_PLAN_URL))
        org.junit.Assert.assertTrue(allowed("https://www.gov.pl/web/planodbudowy/aktualnosci"))
        org.junit.Assert.assertFalse(allowed("http://www.gov.pl"))
        org.junit.Assert.assertFalse(allowed("https://www.gov.pl.example.org"))
        org.junit.Assert.assertFalse(allowed("https://evilgov.pl"))
        org.junit.Assert.assertFalse(allowed("https://example.org@www.gov.pl"))
        org.junit.Assert.assertFalse(allowed("https://www.gov.pl:8443"))
        org.junit.Assert.assertFalse(allowed("file:///data/local/tmp/test"))
        org.junit.Assert.assertFalse(allowed("javascript:alert(1)"))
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
        composeRule.onNodeWithText("Wpisz PIN").assertIsDisplayed()
        composeRule.onNodeWithText("Zaloguj się", substring = false).performClick()
        composeRule.onNodeWithText("Wpisz PIN").assertDoesNotExist()
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithText("Dzień dobry!").assertIsDisplayed()
    }
}
