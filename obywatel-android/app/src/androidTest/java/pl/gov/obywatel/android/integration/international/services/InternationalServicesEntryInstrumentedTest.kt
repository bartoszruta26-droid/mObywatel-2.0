// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class InternationalServicesEntryInstrumentedTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun demonstrationDisabledUntilConsent() {
        composeRule.setContent { MaterialTheme { InternationalServicesEntry(onBack = {}) } }
        composeRule.onAllNodesWithText("Uruchom lokalną próbkę").assertCountEquals(2)
        composeRule.onAllNodesWithText("Uruchom lokalną próbkę")[0].assertIsNotEnabled()
        composeRule.onAllNodesWithText("Uruchom lokalną próbkę")[1].assertIsNotEnabled()
        composeRule.onNode(isToggleable()).performClick()
        composeRule.onAllNodesWithText("Uruchom lokalną próbkę")[0].performScrollTo().assertIsEnabled().performClick()
        composeRule.onNodeWithText("Wynik demonstracyjny — dane syntetyczne").performScrollTo().assertIsDisplayed()
        composeRule.onNode(isToggleable()).performScrollTo().performClick()
        composeRule.onNodeWithText("Wynik demonstracyjny — dane syntetyczne").assertDoesNotExist()
    }

    @Test fun showsPublicContractReview() {
        composeRule.setContent { MaterialTheme { InternationalServicesEntry(onBack = {}) } }
        composeRule.onNodeWithText("Podgląd kontraktu OpenAPI").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wybierz specyfikację").performScrollTo().assertIsEnabled()
    }
}
