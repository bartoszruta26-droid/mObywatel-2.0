// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ui.documents

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test

class CredentialEditorLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun longRecognitionResultDoesNotHideFormOrAppearanceAction() {
        composeRule.setContent {
            Box(Modifier.height(320.dp)) {
                CredentialEditorLayout(
                    header = { repeat(40) { Text("Wynik OCR $it") } },
                    body = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text("Formularz danych")
                            repeat(30) { Text("Pole $it") }
                        }
                    },
                    footer = { Text("Edytuj wygląd graficzny") }
                )
            }
        }
        composeRule.onNodeWithText("Formularz danych").assertIsDisplayed()
        composeRule.onNodeWithText("Edytuj wygląd graficzny").assertIsDisplayed()
        composeRule.onNodeWithText("Wynik OCR 39").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Formularz danych").assertIsDisplayed()
        composeRule.onNodeWithText("Pole 29").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Edytuj wygląd graficzny").assertIsDisplayed()
    }

    @Test
    fun editorWithoutHeaderUsesAvailableViewport() {
        composeRule.setContent {
            Box(Modifier.height(240.dp)) {
                CredentialEditorLayout(header = null, body = { Text("Formularz danych") })
            }
        }
        composeRule.onNodeWithTag("credential-editor-header").assertDoesNotExist()
        composeRule.onNodeWithTag("credential-editor-body").assertIsDisplayed()
        composeRule.onNodeWithText("Formularz danych").assertIsDisplayed()
    }
}
