// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

class PublicResourcePanelInstrumentedTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun odsDoesNotOpenUntilSymbolIsValid() {
        var opened: String? = null
        composeRule.setContent { MaterialTheme { PublicResourcePanel(onOpenExternal = { opened = it }, onBack = {}) } }
        composeRule.onNodeWithText("Otwórz dokument w ODS").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Symbol dokumentu, np. A/RES/55/2").performScrollTo().performTextInput("A/RES/55/2")
        composeRule.onNodeWithText("Otwórz dokument w ODS").performScrollTo().assertIsEnabled().performClick()
        composeRule.runOnIdle { assertEquals("https://docs.un.org/en/A/RES/55/2", opened) }
    }

    @Test fun populationFilterChangesLocalCount() {
        val page = UnhcrPopulationPage(listOf(
            UnhcrPopulationRecord("2025-12", "REF", "POL", "Polska", "IND", BigDecimal.ONE, "TOT", BigDecimal.TEN),
            UnhcrPopulationRecord("2025-12", "REF", "DEU", "Niemcy", "IND", BigDecimal.ONE, "TOT", BigDecimal.ZERO)
        ), 1, true)
        composeRule.setContent {
            MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) { UnhcrPopulationPreview(page) } }
        }
        composeRule.onNodeWithText("Kod kraju").performScrollTo().performTextInput("POL")
        composeRule.onNodeWithText("Widoczne rekordy: 1 z 2 na tej stronie").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wyczyść filtry").performScrollTo().performClick()
        composeRule.onNodeWithText("Widoczne rekordy: 2 z 2 na tej stronie").performScrollTo().assertIsDisplayed()
    }
}
