// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MailComposeExitTest {
    @get:Rule val compose = createComposeRule()

    @Test fun dirtyDraftCanStayOrExplicitlyDiscard() {
        var exits = 0
        val initial = MailDraft()
        compose.setContent {
            MaterialTheme { MailComposeScreen(initial, false, "", { exits++ }, {}) }
        }
        compose.onNodeWithTag("mail-compose-to").performTextInput("a@example.org")
        compose.onNodeWithText("‹ Powrót").performClick()
        compose.onNodeWithText("Niezapisane zmiany").assertIsDisplayed()
        compose.onNodeWithText("Kontynuuj edycję").performClick()
        compose.onNodeWithTag("mail-compose-to").assertTextContains("a@example.org")
        compose.runOnIdle { assertEquals(0, exits) }
        compose.onNodeWithText("‹ Powrót").performClick()
        compose.onNodeWithText("Odrzuć zmiany").performClick()
        compose.runOnIdle { assertEquals(1, exits) }
    }

    @Test fun onlySuccessfulSaveUpdatesExitBaseline() {
        var exits = 0
        var saveSuccess = false
        val initial = MailDraft()
        compose.setContent {
            MaterialTheme {
                MailComposeScreen(initial, false, "", { exits++ }, {},
                    onSaveDraft = { _, complete -> complete(saveSuccess) })
            }
        }
        compose.onNodeWithTag("mail-compose-to").performTextInput("a@example.org")
        compose.onNodeWithText("Zapisz szkic lokalnie").performScrollTo().performClick()
        compose.onNodeWithText("‹ Powrót").performScrollTo().performClick()
        compose.onNodeWithText("Niezapisane zmiany").assertIsDisplayed()
        compose.onNodeWithText("Kontynuuj edycję").performClick()
        compose.runOnIdle { saveSuccess = true }
        compose.onNodeWithText("Zapisz szkic lokalnie").performScrollTo().performClick()
        compose.onNodeWithText("‹ Powrót").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, exits) }
    }

    @Test fun saveAndExitWaitsForSuccessfulCompletionAndAllowsRetry() {
        var exits = 0
        var saves = 0
        var sends = 0
        var completion: ((Boolean) -> Unit)? = null
        var submitted: MailDraft? = null
        val initial = MailDraft()
        compose.setContent {
            MaterialTheme {
                MailComposeScreen(initial, false, "", { exits++ }, { sends++ },
                    onSaveDraft = { value, complete ->
                        submitted = value
                        saves++
                        completion = complete
                    })
            }
        }
        compose.onNodeWithTag("mail-compose-to").performTextInput("a@example.org")
        compose.onNodeWithText("‹ Powrót").performClick()
        compose.onNodeWithText("Zapisz i wyjdź").performClick()
        compose.onNodeWithText("Zapisz i wyjdź").assertIsNotEnabled()
        compose.onNodeWithText("Odrzuć zmiany").assertIsNotEnabled()
        compose.onNodeWithText("Kontynuuj edycję").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(1, saves)
            assertEquals("a@example.org", submitted?.to)
            assertEquals(initial.id, submitted?.id)
            assertEquals(0, exits)
            assertEquals(0, sends)
            requireNotNull(completion)(false)
        }
        compose.onNodeWithText("Niezapisane zmiany").assertIsDisplayed()
        compose.onNodeWithText("Kontynuuj edycję").performClick()
        compose.onNodeWithTag("mail-compose-to").assertTextContains("a@example.org")
        compose.onNodeWithText("‹ Powrót").performClick()
        compose.onNodeWithText("Zapisz i wyjdź").performClick()
        compose.runOnIdle {
            assertEquals(2, saves)
            assertEquals(0, exits)
            requireNotNull(completion)(true)
        }
        compose.runOnIdle {
            assertEquals(1, exits)
            assertEquals(0, sends)
        }
    }

    @Test fun saveAndExitIsUnavailableWithoutLocalDraftStore() {
        val initial = MailDraft()
        compose.setContent {
            MaterialTheme { MailComposeScreen(initial, false, "", {}, {}) }
        }
        compose.onNodeWithTag("mail-compose-to").performTextInput("a@example.org")
        compose.onNodeWithText("‹ Powrót").performClick()
        compose.onNodeWithText("Zapisz i wyjdź").assertDoesNotExist()
        compose.onNodeWithText("Odrzuć zmiany").assertIsDisplayed()
    }
}
