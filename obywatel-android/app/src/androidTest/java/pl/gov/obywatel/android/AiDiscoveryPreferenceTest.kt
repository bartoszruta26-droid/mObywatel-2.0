// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AiDiscoveryPreferenceTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun publicVariantSelectionPersistsPreferenceWithoutInstallationAuthority() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("assistant_settings_v1", 0)
        val previous = preferences.getString("preferred_model", null)
        val variant = publicQwenVariants.first()
        try {
            assertTrue(preferences.edit().remove("preferred_model").commit())
            composeRule.setContent {
                MaterialTheme { AiSettingsScreen(onBack = {}) }
            }
            composeRule.onNodeWithText("Modele Qwen • GGUF").performScrollTo().performClick()
            composeRule.onNodeWithTag("ai-prefer:${variant.id}").performScrollTo().performClick()

            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText(
                    "Preferowany wariant zapisany. Instalację wybierz w katalogu modeli."
                ).fetchSemanticsNodes().isNotEmpty()
            }

            assertEquals(variant.id, AssistantPreferences.preferredModel(context))
            composeRule.onNodeWithText(
                "Brak zaufanego katalogu instalacyjnego i skonfigurowanego silnika LLM."
            ).assertDoesNotExist()
            composeRule.onNodeWithText("Wybierz i skonfiguruj").assertDoesNotExist()
        } finally {
            val editor = preferences.edit()
            if (previous == null) editor.remove("preferred_model")
            else editor.putString("preferred_model", previous)
            assertTrue(editor.commit())
        }
    }
}
