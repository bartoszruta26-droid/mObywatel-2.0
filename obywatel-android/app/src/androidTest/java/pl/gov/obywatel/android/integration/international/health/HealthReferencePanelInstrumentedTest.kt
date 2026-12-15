// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class HealthReferencePanelInstrumentedTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun pagedBundleShowsLocalAndReportedCountsSeparately() {
        val review = FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"searchset","total":500,"link":[{"relation":"next","url":"https://example.invalid/synthetic"}],"entry":[{"resource":{"resourceType":"Patient"}}]}""")
        composeRule.setContent {
            MaterialTheme { HealthReferencePanel(review, null, {}, {}, {}) }
        }
        composeRule.onNodeWithText("Liczba wpisów: 1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Łączna liczba wyników deklarowana w pakiecie: 500").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pakiet wskazuje dalszą stronę wyników. Nie pobieramy jej automatycznie.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("example.invalid", substring = true).assertDoesNotExist()
    }

    @Test fun pickerDisabledWhileReading() {
        var calls = 0
        composeRule.setContent {
            MaterialTheme { HealthReferencePanel(null, null, { calls++ }, {}, {}, busy = true) }
        }
        composeRule.onNodeWithText("Wybierz lokalny plik FHIR").performScrollTo().assertIsNotEnabled()
        composeRule.runOnIdle { assertEquals(0, calls) }
    }
}
