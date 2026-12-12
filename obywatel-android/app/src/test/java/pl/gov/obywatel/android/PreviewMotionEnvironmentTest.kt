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

    @Test fun unavailableObserverDoesNotOverrideSuccessfulPreferenceRead() {
        val environment = observedPreviewMotionEnvironment(true, true, false)
        assertTrue(environment.allowed)
        assertTrue(environment.isActive(true))
        assertFalse(environment.observationAvailable)
    }

    @Test fun observedPreferenceAndLifecycleMustBothAllowMotion() {
        for (allowed in listOf(false, true)) {
            for (resumed in listOf(false, true)) {
                for (observed in listOf(false, true)) {
                    assertEquals(allowed && resumed,
                        observedPreviewMotionEnvironment(allowed, resumed, observed).isActive(true))
                }
            }
        }
    }
    @Test fun failedReadIsNotConfirmedSystemRestriction() {
        val unknown = observedPreviewMotionEnvironment(false, true, false, readAvailable = false)
        assertFalse(unknown.isActive(true))
        assertFalse(unknown.shouldClearRequest())
        assertFalse(unknown.readAvailable)
        assertTrue(unknown.copy(allowed = true, readAvailable = true).isActive(true))
        assertTrue(observedPreviewMotionEnvironment(false, true, false).shouldClearRequest())
    }
}
