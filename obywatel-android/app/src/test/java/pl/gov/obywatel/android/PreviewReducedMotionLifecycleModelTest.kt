// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewReducedMotionLifecycleModelTest {
    @Test fun repeatedRestrictionAndPauseDoNotReuseOldReadingsOrAnnouncements() {
        val session = PreviewMotionSession()
        var notice = PreviewSensorNotice.NONE
        var registrations = 0
        var unregistrations = 0
        var clock = 1_000_000_000L

        fun nextBoundary(requested: Boolean, allowed: Boolean, resumed: Boolean): PreviewSensorNotice {
            val environment = PreviewMotionEnvironment(allowed, resumed)
            if (environment.isActive(requested)) {
                assertTrue(session.start(clock) { registrations += 1; true })
            } else {
                session.stop { unregistrations += 1 }
            }
            notice = nextPreviewSensorNotice(notice, requested, session.sensorState, allowed)
            return notice
        }

        repeat(120) { cycle ->
            assertEquals(PreviewSensorNotice.WAITING, nextBoundary(true, true, true))
            assertTrue(session.noteFirstSampleTimeout())
            assertEquals(PreviewSensorNotice.DELAYED, nextBoundary(true, true, true))
            val previouslyDelivered = clock + 1_000_000L
            checkNotNull(session.sample(0f, 0f, previouslyDelivered, receivedAtNanos = previouslyDelivered))
            assertEquals(PreviewSensorNotice.RECOVERED, nextBoundary(true, true, true))

            clock += 50_000_000L
            assertEquals(PreviewSensorNotice.SYSTEM_DISABLED, nextBoundary(true, false, true))
            assertEquals(PreviewSensorNotice.NONE, nextBoundary(true, true, false))
            assertEquals(PreviewSensorNotice.WAITING, nextBoundary(true, true, true))
            assertNull(session.sample(0f, 0f, previouslyDelivered, receivedAtNanos = clock))
            assertEquals(PreviewSensorNotice.WAITING, nextBoundary(true, true, true))

            val newDelivery = clock + 1_000_000L
            checkNotNull(session.sample(0f, 0f, newDelivery, receivedAtNanos = newDelivery))
            assertEquals(PreviewSensorNotice.NONE, nextBoundary(true, true, true))
            assertEquals(PreviewSensorNotice.NONE, nextBoundary(false, true, true))
            assertEquals(PreviewSensorState.INACTIVE, session.sensorState)
            assertFalse(PreviewMotionEnvironment(allowed = true, resumed = true).isActive(false))
            assertEquals(2 * (cycle + 1), registrations)
            assertEquals(registrations, unregistrations)
            clock += 50_000_000L
        }
    }

    @Test fun turningMotionOffDuringInterruptedStreamDoesNotAnnounceRecoveryInNewSession() {
        val session = PreviewMotionSession()
        var notice = PreviewSensorNotice.NONE
        var registrations = 0
        var unregistrations = 0
        var start = 1_000_000_000L
        fun sync(requested: Boolean, allowed: Boolean, resumed: Boolean): PreviewSensorNotice {
            if (PreviewMotionEnvironment(allowed, resumed).isActive(requested)) {
                assertTrue(session.start(start) { registrations += 1; true })
            } else {
                session.stop { unregistrations += 1 }
            }
            notice = nextPreviewSensorNotice(notice, requested, session.sensorState, allowed)
            return notice
        }

        repeat(120) { cycle ->
            assertEquals(PreviewSensorNotice.WAITING, sync(true, true, true))
            val first = start + 40_000_000L
            checkNotNull(session.sample(0f, 0f, first, receivedAtNanos = first))
            assertEquals(PreviewSensorNotice.NONE, sync(true, true, true))
            val deadline = first + PREVIEW_STREAM_TIMEOUT_MILLIS * 1_000_000L
            assertTrue(session.noteStreamTimeout(deadline))
            assertEquals(PreviewSensorNotice.INTERRUPTED, sync(true, true, true))

            // Apply the OS preference at alternating sides of the pause boundary.
            if (cycle % 2 == 0) {
                assertEquals(PreviewSensorNotice.SYSTEM_DISABLED, sync(true, false, true))
                assertEquals(PreviewSensorNotice.SYSTEM_DISABLED, sync(true, false, false))
            } else {
                assertEquals(PreviewSensorNotice.NONE, sync(true, true, false))
                assertEquals(PreviewSensorNotice.SYSTEM_DISABLED, sync(true, false, false))
            }
            assertEquals(PreviewSensorState.INACTIVE, session.sensorState)
            assertFalse(session.noteStreamTimeout(deadline + 1_000_000L))
            assertEquals(PreviewSensorNotice.NONE, sync(true, true, false))

            start = deadline + 60_000_000L
            assertEquals(PreviewSensorNotice.WAITING, sync(true, true, true))
            val queued = start - 1L
            assertNull(session.sample(15f, -15f, queued, receivedAtNanos = start))
            assertEquals(PreviewSensorNotice.WAITING, sync(true, true, true))
            val newDelivery = start + 40_000_000L
            assertEquals(PreviewTilt(), session.sample(2f, -3f, newDelivery, receivedAtNanos = newDelivery))
            assertEquals(PreviewSensorNotice.NONE, sync(true, true, true))
            assertEquals(PreviewSensorNotice.NONE, sync(false, true, true))
            assertEquals(2 * (cycle + 1), registrations)
            assertEquals(registrations, unregistrations)
            start = newDelivery + 60_000_000L
        }
    }
}
