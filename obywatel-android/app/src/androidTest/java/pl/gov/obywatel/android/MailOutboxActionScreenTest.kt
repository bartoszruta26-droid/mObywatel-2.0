// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class MailOutboxActionScreenTest {
    @get:Rule val compose = createComposeRule()
    private val binding = "a".repeat(64)
    private val record = MailOutboxRecord("40e93b71-a213-4b9d-9f4b-8b9011c9a9e3", binding, "b".repeat(64))

    @Test fun queuedActionRequiresExplicitConfirmation() {
        var selected: MailOutboxUiAction? = null
        var calls = 0
        compose.setContent {
            MaterialTheme {
                MailOutboxContent(listOf(MailOutboxPreview(record, "Temat")), false, "", {}, {},
                    currentBinding = binding, onAction = { observed, action ->
                        check(observed == record)
                        selected = action
                        calls++
                    })
            }
        }
        compose.onNodeWithText("Wyślij").performClick()
        compose.onNodeWithText("Potwierdź").assertIsDisplayed()
        compose.runOnIdle { check(calls == 0) }
        compose.onNodeWithText("Nie teraz").performClick()
        compose.runOnIdle { check(calls == 0) }
        compose.onNodeWithText("Anuluj wiadomość").performClick()
        compose.onNodeWithText("Potwierdź").performClick()
        compose.runOnIdle { check(calls == 1 && selected == MailOutboxUiAction.CANCEL) }
    }

    @Test fun uncertainMessageOffersNoMutatingActions() {
        compose.setContent {
            MaterialTheme {
                MailOutboxContent(listOf(MailOutboxPreview(record.copy(state = MailOutboxState.UNCERTAIN), "Temat")),
                    false, "", {}, {}, currentBinding = binding,
                    onAction = { _, _ -> error("Uncertain message must not be changed") })
            }
        }
        compose.onNodeWithText("Wynik niepewny — nie ponawiaj").assertIsDisplayed()
        compose.onNodeWithText("Wyślij").assertDoesNotExist()
        compose.onNodeWithText("Przywróć do kolejki").assertDoesNotExist()
        compose.onNodeWithText("Anuluj wiadomość").assertDoesNotExist()
    }
}
