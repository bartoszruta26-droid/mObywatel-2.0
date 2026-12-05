// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.gov.obywatel.android.ui.theme.ObywatelTheme

class LocalExpiryScreenTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun showsUpcomingDatesAndRefreshWithoutReadingPrivateData() {
        var refreshCount = 0
        var backCount = 0
        val today = LocalDate.of(2028, 2, 29)
        val summary = LocalExpiryCatalog.summarize(mapOf("passportExpiryDate" to today.toString()), today)
        composeRule.setContent {
            ObywatelTheme {
                LocalExpiryContent(Result.success(summary), { backCount++ }, { refreshCount++ })
            }
        }
        composeRule.onNodeWithText("Terminy dokumentów").assertIsDisplayed()
        composeRule.onNodeWithText("Daty pochodzą z danych zapisanych lokalnie.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Odśwież terminy").performClick()
        composeRule.runOnIdle { assertEquals(1, refreshCount) }
        composeRule.onNodeWithText("Najbliższe 90 dni (1)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Termin dzisiaj").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wstecz").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(1, backCount) }
    }
}
