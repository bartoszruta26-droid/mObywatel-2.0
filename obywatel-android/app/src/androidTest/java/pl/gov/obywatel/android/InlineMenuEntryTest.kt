// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class InlineMenuEntryTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun entriesExpandIndependentlyWithoutNavigation() {
        composeRule.setContent {
            MaterialTheme {
                Column {
                    InlineMenuEntry("A", "Opis A", "inline-a") { Text("Treść A") }
                    InlineMenuEntry("B", "Opis B", "inline-b") { Text("Treść B") }
                }
            }
        }
        composeRule.onNodeWithText("Treść A").assertDoesNotExist()
        composeRule.onNodeWithTag("inline-a").performClick()
        composeRule.onNodeWithText("Treść A").assertIsDisplayed()
        composeRule.onNodeWithTag("inline-b").performClick()
        composeRule.onNodeWithText("Treść A").assertIsDisplayed()
        composeRule.onNodeWithText("Treść B").assertIsDisplayed()
        composeRule.onNodeWithTag("inline-a").performClick()
        composeRule.onNodeWithText("Treść A").assertDoesNotExist()
        composeRule.onNodeWithText("Treść B").assertIsDisplayed()
    }

    @Test fun qrMenuOffersExpandBeforeCreatingOrScanning() {
        composeRule.setContent { MaterialTheme { QrToolsScreen() } }
        composeRule.onNodeWithTag("qr-create-offer").assertDoesNotExist()
        composeRule.onNodeWithTag("qr-section-create").performScrollTo().performClick()
        composeRule.onNodeWithTag("qr-create-offer").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("qr-offer-image").assertDoesNotExist()
        composeRule.onNodeWithTag("qr-section-scan").performScrollTo().performClick()
        composeRule.onNodeWithTag("qr-scan-offer").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("qr-create-offer").assertExists()
        composeRule.onNodeWithTag("qr-section-create").performScrollTo().performClick()
        composeRule.onNodeWithTag("qr-create-offer").assertDoesNotExist()
        composeRule.onNodeWithTag("qr-scan-offer").assertExists()
        composeRule.onNodeWithTag("qr-section-create").performScrollTo().performClick()
        composeRule.onNodeWithTag("qr-create-offer").assertExists()
        composeRule.onNodeWithTag("qr-offer-image").assertDoesNotExist()
    }
}
