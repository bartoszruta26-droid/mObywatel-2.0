// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveOpticalFramePacerTest {
    @Test
    fun nominalSixtyHertzWithShortVsyncIntervalsDoesNotSkipFrames() {
        val pacer = AdaptiveOpticalFramePacer(60f)
        assertEquals(120, (0L until 120L).count { pacer.onFrame(it * 16_666_666L) })
    }

    @Test
    fun specularOverlayAt120HertzUsesEverySecondFrame() {
        val pacer = AdaptiveOpticalFramePacer(120f, 16_000_000L)
        assertEquals(60, (0L until 120L).count { pacer.onFrame(it * 8_333_333L) })
    }

    @Test
    fun lowCostModeAt60HertzUpdatesEverySecondFrame() {
        val pacer = AdaptiveOpticalFramePacer(60f, 33_000_000L)
        assertEquals(60, (0L until 120L).count { pacer.onFrame(it * 16_666_666L) })
    }

    @Test
    fun overloadedPacerThrottlesThenRecoversAfterStableFrames() {
        val pacer = AdaptiveOpticalFramePacer(60f)
        var now = 0L
        assertTrue(pacer.onFrame(now))
        repeat(4) { now += 40_000_000L; pacer.onFrame(now) }
        assertFalse(pacer.onFrame(now + 16_666_666L))
        now += 16_666_666L
        assertTrue(pacer.onFrame(now + 16_666_666L))
        now += 16_666_666L
        repeat(90) { now += 16_666_666L; pacer.onFrame(now) }
        now += 16_666_666L
        assertTrue(pacer.onFrame(now))
    }

    @Test
    fun invalidRateAndRepeatedFrameTimestampAreHandled() {
        val pacer = AdaptiveOpticalFramePacer(Float.NaN)
        assertTrue(pacer.onFrame(0L))
        assertFalse(pacer.onFrame(0L))
        assertFalse(pacer.onFrame(-1L))
        assertTrue(pacer.onFrame(16_666_666L))
    }
}
