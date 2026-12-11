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

    @Test fun restoringSystemPreferenceWithoutNewRequestRemainsStatic() {
        var requested = true
        var state = PreviewMotionEnvironment(allowed = true, resumed = true)
        assertTrue(state.isActive(requested))
        state = state.copy(allowed = false)
        requested = false
        assertFalse(state.isActive(requested))
        state = state.copy(resumed = false, allowed = true)
        assertFalse(state.isActive(requested))
        state = state.copy(resumed = true)
        assertFalse(state.isActive(requested))
        requested = true
        assertTrue(state.isActive(requested))
    }

    @Test fun disabledSystemMotionCannotBeBypassedByLifecycleTransitions() {
        val disabled = PreviewMotionEnvironment(allowed = false, resumed = false)
        repeat(100) {
            assertFalse(disabled.isActive(true))
            assertFalse(disabled.copy(resumed = true).isActive(true))
        }
    }

    @Test fun unavailablePreferenceObservationDisablesMotionEvenWhenResumed() {
        val environment = observedPreviewMotionEnvironment(true, true, false)
        assertFalse(environment.allowed)
        assertFalse(environment.isActive(true))
    }

    @Test fun diagnosticSeparatesUnavailableObservationFromReducedMotion() {
        assertEquals(PreviewMotionAvailability.NOT_RESUMED,
            observedPreviewMotionEnvironment(false, false, false).availability)
        assertEquals(PreviewMotionAvailability.OBSERVATION_UNAVAILABLE,
            observedPreviewMotionEnvironment(true, true, false).availability)
        assertEquals(PreviewMotionAvailability.SYSTEM_RESTRICTED,
            observedPreviewMotionEnvironment(false, true, true).availability)
        assertEquals(PreviewMotionAvailability.AVAILABLE,
            observedPreviewMotionEnvironment(true, true, true).availability)
    }

    @Test fun observedPreferenceAndLifecycleMustBothAllowMotion() {
        for (allowed in listOf(false, true)) {
            for (resumed in listOf(false, true)) {
                for (observed in listOf(false, true)) {
                    assertEquals(allowed && resumed && observed,
                        observedPreviewMotionEnvironment(allowed, resumed, observed).isActive(true))
                }
            }
        }
    }
}
