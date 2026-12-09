// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AppHelpScreenTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun topicsCoverCurrentFeaturesAndUseDistinctIcons() {
        assertEquals(appHelpTopics.size, appHelpTopics.map { helpTopicIcon(it.title) }.distinct().size)
        assertTrue(appHelpTopics.any { it.title == "Edycja danych i OCR" })
        assertTrue(appHelpTopics.any { it.title == "Asystent AI i modele lokalne" })
        assertTrue(appHelpTopics.any { it.title == "Bezpieczeństwo i dostęp" })
        assertTrue(appHelpTopics.flatMap { it.paragraphs }.any { "180 sekund" in it })
    }

    @Test fun helpOpensAndCollapsesTopic() {
        val topic = appHelpTopics.first()
        composeRule.setContent { MaterialTheme { AppHelpScreen {} } }
        composeRule.onNodeWithText(topic.paragraphs.first()).assertDoesNotExist()
        composeRule.onNodeWithText(topic.title).performClick()
        composeRule.onNodeWithText(topic.paragraphs.first()).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(topic.title).performScrollTo().performClick()
        composeRule.onNodeWithText(topic.paragraphs.first()).assertDoesNotExist()
    }
}
