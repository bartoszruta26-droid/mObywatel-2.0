// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.test.performTextInput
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
    @Test fun nestedSectionsCloseOnReopeningAndHoistedDraftSurvives() {
        val draft = mutableStateOf("")
        composeRule.setContent {
            MaterialTheme {
                CollapsibleGraphicSettingsSection("Grupa") {
                    CollapsibleGraphicSettingsSection("Podsekcja") {
                        OutlinedTextField(draft.value, { draft.value = it }, label = { Text("Pole") })
                    }
                }
            }
        }
        composeRule.onNodeWithText("Grupa").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Zwinięta"))
        composeRule.onNodeWithText("Grupa").performClick()
        composeRule.onNodeWithText("Podsekcja").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Zwinięta"))
        composeRule.onNodeWithText("Podsekcja").performClick()
        composeRule.onNodeWithText("Pole").performTextInput("Treść")
        composeRule.onNodeWithText("Grupa").performClick()
        composeRule.onNodeWithText("Podsekcja").assertDoesNotExist()
        composeRule.onNodeWithText("Grupa").performClick()
        composeRule.onNodeWithText("Podsekcja").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Zwinięta"))
        composeRule.onNodeWithText("Podsekcja").performClick()
        composeRule.onNodeWithText("Treść").assertIsDisplayed()
    }

}
