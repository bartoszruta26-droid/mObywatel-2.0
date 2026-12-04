// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewSensorNoticeTest {
    private fun update(
        previous: PreviewSensorNotice,
        state: PreviewSensorState,
        enabled: Boolean = true,
        allowed: Boolean = true
    ) = nextPreviewSensorNotice(previous, enabled, state, allowed)

    @Test fun normalStartupIsQuietAndDoesNotReportRecovery() {
        val waiting = update(PreviewSensorNotice.NONE, PreviewSensorState.AWAITING_SAMPLE)
        assertEquals(PreviewSensorNotice.WAITING, waiting)
        assertFalse(waiting.polite)
        assertEquals(PreviewSensorNotice.NONE, update(waiting, PreviewSensorState.RECEIVING))
    }

    @Test fun recoveryAfterDelayAndInterruptionHasStableContent() {
        listOf(PreviewSensorState.DELAYED, PreviewSensorState.INTERRUPTED).forEach { state ->
            val warning = update(PreviewSensorNotice.NONE, state)
            assertTrue(warning.polite)
            var notice = update(warning, PreviewSensorState.RECEIVING)
            assertEquals(PreviewSensorNotice.RECOVERED, notice)
            assertTrue(notice.polite)
            repeat(3_000) {
                val next = update(notice, PreviewSensorState.RECEIVING)
                assertEquals(notice, next)
                notice = next
            }
        }
    }

    @Test fun interruptionCanBeReportedAgainAfterRecovery() {
        val first = update(PreviewSensorNotice.NONE, PreviewSensorState.INTERRUPTED)
        val recovered = update(first, PreviewSensorState.RECEIVING)
        assertEquals(PreviewSensorNotice.INTERRUPTED, update(recovered, PreviewSensorState.INTERRUPTED))
        assertEquals(PreviewSensorNotice.RECOVERED,
            update(PreviewSensorNotice.INTERRUPTED, PreviewSensorState.RECEIVING))
    }

    @Test fun turningMotionOffClearsPendingAndPastRecovery() {
        listOf(PreviewSensorNotice.RECOVERED, PreviewSensorNotice.INTERRUPTED, PreviewSensorNotice.DELAYED)
            .forEach { previous ->
                val cleared = update(previous, PreviewSensorState.RECEIVING, enabled = false)
                assertEquals(PreviewSensorNotice.NONE, cleared)
                assertEquals(PreviewSensorNotice.NONE, update(cleared, PreviewSensorState.RECEIVING))
            }
    }

    @Test fun systemRestrictionTakesPrecedenceAndRestoringItDoesNotAnnounceRecovery() {
        for (sensor in PreviewSensorState.entries) {
            val restricted = update(PreviewSensorNotice.RECOVERED, sensor, allowed = false)
            assertEquals(PreviewSensorNotice.SYSTEM_DISABLED, restricted)
            assertEquals(PreviewSensorNotice.NONE, update(restricted, PreviewSensorState.RECEIVING))
        }
    }

    @Test fun aNewSessionCannotInheritOldRecovery() {
        listOf(PreviewSensorState.INACTIVE, PreviewSensorState.UNAVAILABLE, PreviewSensorState.AWAITING_SAMPLE)
            .forEach { reset ->
                val restarted = update(PreviewSensorNotice.RECOVERED, reset)
                assertEquals(PreviewSensorNotice.NONE, update(restarted, PreviewSensorState.RECEIVING))
            }
    }
}
