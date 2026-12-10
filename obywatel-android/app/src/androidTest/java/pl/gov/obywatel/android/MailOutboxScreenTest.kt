// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class MailOutboxScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun uncertainStateIsVisibleAndRefreshDoesNotSend() {
        val record = MailOutboxRecord("40e93b71-a213-4b9d-9f4b-8b9011c9a9e3",
            "a".repeat(64), "b".repeat(64), MailOutboxState.UNCERTAIN, 2)
        var refreshes = 0
        var exits = 0
        compose.setContent {
            MaterialTheme {
                MailOutboxContent(listOf(MailOutboxPreview(record, "Temat")), false, "",
                    onRefresh = { refreshes++ }, onBack = { exits++ })
            }
        }
        compose.onNodeWithText("Temat").assertIsDisplayed()
        compose.onNodeWithText("Wynik niepewny — nie ponawiaj").assertIsDisplayed()
        compose.onNodeWithText("Wyślij").assertDoesNotExist()
        compose.onNodeWithText("Ponów").assertDoesNotExist()
        compose.onNodeWithText("Odśwież").performClick()
        compose.onNodeWithText("Wróć").performClick()
        compose.runOnIdle { check(refreshes == 1 && exits == 1) }
    }

    @Test fun errorDoesNotAppearAsAnEmptyQueue() {
        compose.setContent {
            MaterialTheme {
                MailOutboxContent(emptyList(), false, "Nie można odczytać rejestru.", {}, {})
            }
        }
        compose.onNodeWithText("Nie można odczytać rejestru.").assertIsDisplayed()
        compose.onNodeWithText("Brak wiadomości w kolejce.").assertDoesNotExist()
    }
}
