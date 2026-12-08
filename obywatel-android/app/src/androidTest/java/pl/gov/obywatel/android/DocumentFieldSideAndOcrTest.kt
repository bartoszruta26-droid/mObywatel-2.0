// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DocumentFieldSideAndOcrTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun sideSelectorOffersAllThreeValues() {
        var selected by mutableStateOf(CREDENTIAL_FIELD_FRONT)
        composeRule.setContent {
            MaterialTheme {
                Row(Modifier.fillMaxWidth()) {
                    OutlinedTextField("Dane", {}, modifier = Modifier.weight(1f))
                    DocumentFieldSideSelector(selected) { selected = it }
                }
            }
        }
        composeRule.onNodeWithText("Awers").performClick()
        composeRule.onNodeWithText("Rewers").performClick()
        composeRule.runOnIdle { assertEquals(CREDENTIAL_FIELD_BACK, selected) }
        composeRule.onNodeWithText("Rewers").performClick()
        composeRule.onNodeWithText("Brak").performClick()
        composeRule.runOnIdle { assertEquals(CREDENTIAL_FIELD_HIDDEN, selected) }
    }

    @Test fun ocrActionsAndAdditionalFieldsAreInitiallyCollapsed() {
        composeRule.setContent {
            MaterialTheme {
                val context = LocalContext.current
                val fields = remember { mutableStateMapOf<String, String>() }
                GeneralDocumentOcrEditor("test", fields, context, extraContent = {
                    Text("Testowe propozycje OCR")
                }) {}
            }
        }
        composeRule.onNodeWithText("Odczyt dokumentu przez OCR").assertIsDisplayed()
        composeRule.onNodeWithText("Testowe propozycje OCR").assertDoesNotExist()
        composeRule.onNodeWithText("Odczyt dokumentu przez OCR").performClick()
        composeRule.onNodeWithText("Testowe propozycje OCR").assertIsDisplayed()
        composeRule.onNodeWithText("Odczyt dokumentu przez OCR").performClick()
        composeRule.onNodeWithText("Testowe propozycje OCR").assertDoesNotExist()
    }
}
