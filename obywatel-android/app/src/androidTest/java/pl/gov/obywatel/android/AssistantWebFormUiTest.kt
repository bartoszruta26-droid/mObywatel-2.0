// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class AssistantWebFormUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun draftNeedsConfirmationAndPreservesLeadingZeros() {
        val forms = assistantPage("""<form><input name="Numer"><input type=password name="Hasło"></form>""").forms
        rule.setContent { MaterialTheme { Column { AssistantWebForms(forms) } } }
        rule.onNodeWithText("Formularz 1 · Numer · pól: 1").performClick()
        rule.onNodeWithText("Wypełnij z AI · pola: 1").performClick()
        rule.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog())).onFirst().performTextInput("Numer: 00123")
        rule.onNodeWithText("Dopasuj dokładnie").performScrollTo().performClick()
        rule.onNodeWithText("00123").assertDoesNotExist()
        rule.onNodeWithText("Wstaw do formularza").performClick()
        rule.onNodeWithText("00123").assertExists()
        rule.onNodeWithText("Wyczyść szkic").performClick()
        rule.onNodeWithText("00123").assertDoesNotExist()
    }
}
