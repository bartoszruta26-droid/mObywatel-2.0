// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyProfile

class AssistantPreferenceTypeFallbackTest {
    @Test
    fun malformedStringPreferencesUseExistingDefaultsWithoutRewritingStorage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("assistant_settings_v1", 0)
        val keys = listOf("mode", "preferred_model", "reply_profile")
        val previous = preferences.all.filterKeys { it in keys }
        try {
            assertTrue(preferences.edit().putInt("mode", 7)
                .putBoolean("preferred_model", true)
                .putFloat("reply_profile", 1.5f).commit())

            assertEquals(AssistantWorkMode.LLM_ONLY, AssistantPreferences.mode(context))
            assertEquals(QwenMcpAgentProfile.DEFAULT_MODEL_ID, AssistantPreferences.preferredModel(context))
            assertEquals(LocalReplyProfile.fromStored(null), AssistantPreferences.replyProfile(context))
            assertEquals(7, preferences.getInt("mode", -1))
            assertTrue(preferences.getBoolean("preferred_model", false))
            assertEquals(1.5f, preferences.getFloat("reply_profile", -1f), 0f)
        } finally {
            val editor = preferences.edit()
            for (key in keys) {
                when (val value = previous[key]) {
                    null -> editor.remove(key)
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                    else -> error("Unsupported saved preference type")
                }
            }
            assertTrue(editor.commit())
        }
    }
}
