// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class AssistantConversationPopupTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun conversationOpensInDialogAndReturnsToOriginalScreen() {
        composeRule.setContent {
            MaterialTheme {
                var open by remember { mutableStateOf(false) }
                Button(onClick = { open = true }) { Text("Otwórz rozmowę") }
                if (open) AssistantConversationPopup(onDismiss = { open = false })
            }
        }
        composeRule.onNodeWithTag("assistant-conversation-popup").assertDoesNotExist()
        composeRule.onNodeWithText("Otwórz rozmowę").performClick()
        composeRule.onNodeWithTag("assistant-conversation-popup").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant-close").performClick()
        composeRule.onNodeWithTag("assistant-conversation-popup").assertDoesNotExist()
        composeRule.onNodeWithText("Otwórz rozmowę").assertIsDisplayed()
    }
}
