// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class LocalPreviewCaptionEditorTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun defaultFieldsAndCustomNotesArePersistedAndReset() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = LocalPreviewCaptionPreferences.preferences(context)
        val before = LocalPreviewCaptionPreferences.read(preferences)
        try {
            LocalPreviewCaptionPreferences.save(preferences, LocalPreviewCaptions(top = "Dawny podpis"))
            composeRule.setContent {
                MaterialTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        LocalPreviewCaptionsEditor()
                    }
                }
            }
            composeRule.onNodeWithTag("preview-caption-top").assertDoesNotExist()
            composeRule.onNodeWithTag("preview-caption-bottom").assertTextContains(DEFAULT_PREVIEW_BOTTOM_CAPTION)
            composeRule.onNodeWithTag("preview-caption-bottom").performScrollTo().performTextReplacement("Kopia do nauki")
            composeRule.onNodeWithTag("preview-captions-save").performScrollTo().performClick()
            composeRule.runOnIdle {
                assertEquals(LocalPreviewCaptions("Dawny podpis", DEFAULT_PREVIEW_BOTTOM_CAPTION + " Kopia do nauki"),
                    LocalPreviewCaptionPreferences.read(preferences))
                assertTrue(DocumentProvenance.LOCAL_PREVIEW_NOTICE.contains("nieurzędowy"))
            }
            composeRule.onNodeWithTag("preview-caption-bottom").assertTextContains(DEFAULT_PREVIEW_BOTTOM_CAPTION + " Kopia do nauki")
            composeRule.onNodeWithText("Przywróć domyślne napisy").performScrollTo().performClick()
            composeRule.onNodeWithTag("preview-caption-top").assertDoesNotExist()
            composeRule.onNodeWithTag("preview-caption-bottom").assertTextContains(DEFAULT_PREVIEW_BOTTOM_CAPTION)
            composeRule.onNodeWithTag("preview-captions-save").performScrollTo().performClick()
            composeRule.runOnIdle {
                assertEquals(LocalPreviewCaptions(top = "Dawny podpis"), LocalPreviewCaptionPreferences.read(preferences))
            }
        } finally {
            LocalPreviewCaptionPreferences.save(preferences, before)
        }
    }
}
