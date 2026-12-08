// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MoreTileStyleTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun sharedNavigationAndResourceTilesKeepTheirClickActions() {
        var navigationClicks = 0
        var resourceClicks = 0
        composeRule.setContent {
            MaterialTheme {
                Column {
                    ProfileActionCard("Ustawienia testowe", "Opis", Icons.Filled.Description) {
                        navigationClicks++
                    }
                    MoreResourceTile("Grupa testowa", "1 dokument", R.drawable.lib_ic_document, "Rozwiń") {
                        resourceClicks++
                    }
                }
            }
        }
        composeRule.onNodeWithText("Ustawienia testowe").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Grupa testowa").assertIsDisplayed().performClick()
        composeRule.runOnIdle {
            assertEquals(1, navigationClicks)
            assertEquals(1, resourceClicks)
        }
    }
}
