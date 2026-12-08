// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue

class AutomaticRecoveryNavigationTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun subdocumentsAreClosedInitiallyAndBackReturnsToMenu() {
        var exited = false
        composeRule.setContent {
            MaterialTheme {
                AutomaticRecoverySettingsScreen(onRestore = { _, _ -> }, restored = null, onBack = { exited = true })
            }
        }
        composeRule.onNodeWithText("Automatyczna kopia zaszyfrowana").assertIsDisplayed()
        for (section in RecoverySettingsSection.values()) {
            composeRule.onNodeWithTag("recovery-section-${section.name}").assertIsDisplayed()
        }
        composeRule.onNodeWithText("Wybierz folder").assertDoesNotExist()
        composeRule.onNodeWithTag("recovery-section-STATUS").performClick()
        composeRule.onNodeWithText("Stan i zapis kopii").assertIsDisplayed()
        composeRule.onNodeWithTag("recovery-section-RESTORE").assertDoesNotExist()
        composeRule.onNodeWithText("‹  Powrót").performClick()
        composeRule.onNodeWithTag("recovery-section-RESTORE").assertIsDisplayed()
        composeRule.onNodeWithText("‹  Powrót").performClick()
        composeRule.runOnIdle { assertTrue(exited) }
    }
}
