// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DiagnosticLevelPersistenceTest {
    @Test fun allLevelsRoundTripThroughAndroidPreferences() {
        withIsolatedPreferences { prefs ->
            assertEquals(DiagnosticLevel.ERROR, DiagnosticLevelPreferences.read(prefs))
            DiagnosticLevel.entries.forEach { level ->
                DiagnosticLevelPreferences.save(prefs, level)
                assertEquals(level, DiagnosticLevelPreferences.read(prefs))
                assertEquals(mapOf("recording_level" to level.name), prefs.all)
            }
        }
    }

    @Test fun wrongTypeAndUnknownNameFallBackWithoutCrash() {
        withIsolatedPreferences { prefs ->
            assertTrue(prefs.edit().putInt("recording_level", 7).commit())
            assertEquals(DiagnosticLevel.ERROR, DiagnosticLevelPreferences.read(prefs))
            assertTrue(prefs.edit().putString("recording_level", "future-level").commit())
            assertEquals(DiagnosticLevel.ERROR, DiagnosticLevelPreferences.read(prefs))
            DiagnosticLevelPreferences.save(prefs, DiagnosticLevel.OFF)
            assertEquals(DiagnosticLevel.OFF, DiagnosticLevelPreferences.read(prefs))
            assertTrue(prefs.edit().clear().commit())
            assertEquals(DiagnosticLevel.ERROR, DiagnosticLevelPreferences.read(prefs))
        }
    }

    @Test fun anInvalidTypeDoesNotChangeTheOtherDiagnosticPreference() {
        withIsolatedPreferences { prefs ->
            assertTrue(prefs.edit()
                .putInt("recording_level", 7)
                .putInt("notification_capacity", 300)
                .commit())
            val beforeInvalidLevel = prefs.all.toMap()
            assertEquals(DiagnosticLevel.ERROR, DiagnosticLevelPreferences.read(prefs))
            assertEquals(300, DiagnosticLevelPreferences.readCapacity(prefs))
            assertEquals(beforeInvalidLevel, prefs.all)

            assertTrue(prefs.edit()
                .putString("recording_level", DiagnosticLevel.OFF.name)
                .putString("notification_capacity", "300")
                .commit())
            val beforeInvalidCapacity = prefs.all.toMap()
            assertEquals(DiagnosticLevel.OFF, DiagnosticLevelPreferences.read(prefs))
            assertEquals(1000, DiagnosticLevelPreferences.readCapacity(prefs))
            assertEquals(beforeInvalidCapacity, prefs.all)

            DiagnosticLevelPreferences.saveCapacity(prefs, 2000)
            assertEquals(DiagnosticLevel.OFF, DiagnosticLevelPreferences.read(prefs))
            assertEquals(2000, DiagnosticLevelPreferences.readCapacity(prefs))
            assertEquals(mapOf("recording_level" to DiagnosticLevel.OFF.name,
                "notification_capacity" to 2000), prefs.all)
        }
    }

    private fun withIsolatedPreferences(block: (android.content.SharedPreferences) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-diagnostic-level-" + UUID.randomUUID()
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        try {
            block(prefs)
        } finally {
            // Flush pending apply writes before removing only this isolated test file.
            prefs.edit().clear().commit()
            context.deleteSharedPreferences(name)
        }
    }
}
