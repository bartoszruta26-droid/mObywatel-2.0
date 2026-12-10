// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class MailDraftAutosaveTest {
    @get:Rule val compose = createComposeRule()

    @Test fun savesOnlyChangedDraftAfterTypingStops() {
        var saves = 0
        var sent = 0
        var submitted: MailDraft? = null
        val initial = MailDraft()
        compose.setContent {
            MaterialTheme {
                MailComposeScreen(initial, false, "", {}, { sent++ },
                    autoSaveInitiallyEnabled = true,
                    onSaveDraft = { value, complete ->
                        submitted = value
                        saves++
                        complete(true)
                    })
            }
        }
        compose.mainClock.autoAdvance = false
        try {
            compose.mainClock.advanceTimeBy(6000)
            compose.runOnIdle { assertEquals(0, saves) }
            compose.onNodeWithTag("mail-compose-to").performTextInput("a@example.org")
            compose.mainClock.advanceTimeBy(3000)
            compose.runOnIdle { assertEquals(0, saves) }
            compose.onNodeWithTag("mail-compose-to").performTextInput(", b@example.org")
            compose.mainClock.advanceTimeBy(3000)
            compose.runOnIdle { assertEquals(0, saves) }
            compose.mainClock.advanceTimeBy(3000)
            compose.runOnIdle {
                assertEquals(1, saves)
                assertEquals("a@example.org, b@example.org", submitted?.to)
                assertEquals(initial.id, submitted?.id)
                assertEquals(0, sent)
            }
            compose.mainClock.advanceTimeBy(6000)
            compose.runOnIdle { assertEquals(1, saves) }
        } finally { compose.mainClock.autoAdvance = true }
    }

    @Test fun failedAutomaticSaveWaitsForAnotherEdit() {
        var saves = 0
        val initial = MailDraft()
        compose.setContent {
            MaterialTheme {
                MailComposeScreen(initial, false, "", {}, {},
                    autoSaveInitiallyEnabled = true,
                    onSaveDraft = { _, complete -> saves++; complete(false) })
            }
        }
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithTag("mail-compose-to").performTextInput("a@example.org")
            compose.mainClock.advanceTimeBy(6000)
            compose.runOnIdle { assertEquals(1, saves) }
            compose.mainClock.advanceTimeBy(12000)
            compose.runOnIdle { assertEquals(1, saves) }
            compose.onNodeWithTag("mail-compose-to").performTextInput(", b@example.org")
            compose.mainClock.advanceTimeBy(6000)
            compose.runOnIdle { assertEquals(2, saves) }
        } finally { compose.mainClock.autoAdvance = true }
    }
}
