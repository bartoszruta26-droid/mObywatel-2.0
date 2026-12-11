// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PreviewMotionObservationTest {
    @Test fun missingObservationAndConfirmedRestrictionAreDistinct() {
        val missing = observedPreviewMotionEnvironment(true, true, false)
        val restricted = observedPreviewMotionEnvironment(false, true, true)
        assertEquals(PreviewMotionObservation.OBSERVATION_UNAVAILABLE, missing.observation)
        assertEquals(PreviewMotionObservation.SYSTEM_RESTRICTED, restricted.observation)
        assertFalse(missing.isActive(true))
        assertFalse(restricted.isActive(true))
        assertTrue(missing.shouldClearRequest())
        assertTrue(restricted.shouldClearRequest())
    }

    @Test fun pausePreservesObservationWithoutPermittingMotion() {
        val paused = observedPreviewMotionEnvironment(false, true, false).copy(resumed = false)
        assertFalse(paused.observationAvailable)
        assertEquals(PreviewMotionObservation.NOT_RESUMED, paused.observation)
        assertFalse(paused.isActive(true))
        assertFalse(paused.shouldClearRequest())
    }

    @Test fun confirmedAllowedAndResumedStillRequiresExplicitRequest() {
        val available = observedPreviewMotionEnvironment(true, true, true)
        assertEquals(PreviewMotionObservation.AVAILABLE, available.observation)
        assertFalse(available.isActive(false))
        assertTrue(available.isActive(true))
    }
}
