// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.gov.obywatel.android.ui.theme.ObywatelTheme

class LocalExpiryRemindersScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun displaysLocalOnlyDisclosureAndAccessibleOptInWithoutEnablingIt() {
        var backCount = 0
        composeRule.setContent {
            ObywatelTheme { LocalExpiryRemindersScreen(onBack = { backCount++ }) }
        }
        composeRule.onNodeWithText("Terminy i powiadomienia").assertIsDisplayed()
        composeRule.onNodeWithText("Lista nie potwierdza ważności ani autentyczności dokumentów.", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Przypomnienia lokalne").assertIsDisplayed()
        composeRule.onNodeWithText("‹ Powrót").performClick()
        assertEquals(1, backCount)
    }
}
