// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewMotionEnvironmentTest {
    @Test fun allCombinationsRequireRequestPermissionAndResumedScreen() {
        for (requested in listOf(false, true)) {
            for (allowed in listOf(false, true)) {
                for (resumed in listOf(false, true)) {
                    assertEquals(
                        "requested=$requested allowed=$allowed resumed=$resumed",
                        requested && allowed && resumed,
                        PreviewMotionEnvironment(allowed, resumed).isActive(requested)
                    )
                }
            }
        }
    }

    @Test fun pausingStopsRequestedMotion() {
        val active = PreviewMotionEnvironment(allowed = true, resumed = true)
        assertTrue(active.isActive(true))
        assertFalse(active.copy(resumed = false).isActive(true))
    }

    @Test fun changingSystemPreferenceStopsRequestedMotion() {
        val active = PreviewMotionEnvironment(allowed = true, resumed = true)
        assertFalse(active.copy(allowed = false).isActive(true))
    }

    @Test fun resumedScreenWithoutRequestStaysStatic() {
        val paused = PreviewMotionEnvironment(allowed = true, resumed = false)
        assertFalse(paused.copy(resumed = true).isActive(false))
    }
}
