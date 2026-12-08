// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class OfficialMailNotificationScreenTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun scaffoldOffersAccountSettingsWithoutClaimingDelivery() {
        var opens = 0
        composeRule.setContent {
            MaterialTheme {
                OfficialMailNotificationScreen(onBack = {}, onOpenMailSettings = { opens++ })
            }
        }
        composeRule.onNodeWithText("Korespondencja urzędowa", substring = false).assertIsDisplayed()
        composeRule.onNodeWithTag("official-mail-status").assertIsDisplayed()
        composeRule.onNodeWithText("Ustawienia konta pocztowego").performClick()
        composeRule.runOnIdle { assertEquals(1, opens) }
    }
}
