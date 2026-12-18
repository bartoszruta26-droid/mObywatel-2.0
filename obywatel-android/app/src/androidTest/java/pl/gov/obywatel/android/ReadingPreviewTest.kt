// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class ReadingPreviewTest {
    @get:Rule val ui = createComposeRule()

    @Test fun noAutomaticPlaybackOrNavigation() {
        val link = "https://site.example/course/view.php?id=7"
        ui.setContent { MaterialTheme { ReadingAction("Test", "Kurs $link") } }
        ui.onNodeWithText("Czytaj głosem Androida").assertDoesNotExist()
        ui.onNodeWithText("Lektor i odsyłacze").performClick()
        ui.onNodeWithText("Otwórz Moodle · site.example").assertExists()
        ui.onNodeWithText("Czytaj głosem Androida").assertExists()
        ui.onNodeWithText("Zatrzymaj odczyt").assertDoesNotExist()
        ui.onNodeWithText("Zamknij").performClick()
        ui.onNodeWithText("Czytaj głosem Androida").assertDoesNotExist()
    }

    @Test fun noPartialLinkAtEndOfMailPreview() {
        ui.setContent {
            MaterialTheme {
                ReadingPreview("Test", "Kurs https://site.example/course/view.php?id=1", true) {}
            }
        }
        ui.onNodeWithText("Otwórz Moodle · site.example").assertDoesNotExist()
        ui.onNodeWithText("To fragment.", substring = true).assertExists()
    }
}
