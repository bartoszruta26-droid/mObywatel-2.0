// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class CollapsibleGraphicSettingsSectionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun sectionsStartClosedAndExpandIndependently() {
        composeRule.setContent {
            MaterialTheme {
                Column {
                    CollapsibleGraphicSettingsSection("Sekcja A") {
                        Text("Ustawienie A")
                    }
                    CollapsibleGraphicSettingsSection("Sekcja B") {
                        Text("Ustawienie B")
                    }
                }
            }
        }
        composeRule.onNodeWithText("Ustawienie A").assertDoesNotExist()
        composeRule.onNodeWithText("Ustawienie B").assertDoesNotExist()
        composeRule.onNodeWithText("Sekcja A").performClick()
        composeRule.onNodeWithText("Ustawienie A").assertIsDisplayed()
        composeRule.onNodeWithText("Ustawienie B").assertDoesNotExist()
        composeRule.onNodeWithText("Sekcja B").performClick()
        composeRule.onNodeWithText("Ustawienie B").assertIsDisplayed()
        composeRule.onNodeWithText("Sekcja A").performClick()
        composeRule.onNodeWithText("Ustawienie A").assertDoesNotExist()
        composeRule.onNodeWithText("Ustawienie B").assertIsDisplayed()
    }
}
