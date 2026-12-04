// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewMotionFilterTest {
    private fun close(a: Float, b: Float, tolerance: Float = 0.01f) {
        check(abs(a-b) < tolerance) { "$a != $b" }
    }

    @Test fun neutralFirstSample() {
        val f=PreviewMotionFilter(); val p=f.update(70f,-40f,1); close(p.pitch,0f); close(p.roll,0f)
    }

    @Test fun pitchResponse() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); check(f.update(15f,0f,100_000_001).pitch>0f)
    }

    @Test fun negativeRollResponse() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); check(f.update(0f,-15f,100_000_001).roll<0f)
    }

    @Test fun axisIndependence() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); close(f.update(15f,0f,100_000_001).roll,0f)
    }

    @Test fun positiveBound() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); repeat(30){ f.update(90f,90f,20_000_001L*(it+1)) }; check(f.current.pitch in 0f..24f && f.current.roll in 0f..24f)
    }

    @Test fun negativeBound() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); repeat(30){ f.update(-90f,-90f,20_000_001L*(it+1)) }; check(f.current.pitch in -24f..0f && f.current.roll in -24f..0f)
    }

    @Test fun positiveWrap() {
        val f=PreviewMotionFilter(); f.update(0f,179f,1); check(f.update(0f,-179f,100_000_001).roll in 0f..2f)
    }

    @Test fun negativeWrap() {
        val f=PreviewMotionFilter(); f.update(0f,-179f,1); check(f.update(0f,179f,100_000_001).roll in -2f..0f)
    }

    @Test fun nanRejected() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); val p=f.update(10f,0f,100_000_001); check(f.update(Float.NaN,0f,200_000_001)==p)
    }

    @Test fun infiniteRejected() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); val p=f.update(0f,10f,100_000_001); check(f.update(0f,Float.POSITIVE_INFINITY,200_000_001)==p)
    }

    @Test fun duplicateTimestamp() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); val p=f.update(10f,0f,100_000_001); check(f.update(24f,24f,100_000_001)==p)
    }

    @Test fun outOfOrderTimestamp() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); val p=f.update(10f,0f,100_000_001); check(f.update(24f,24f,90_000_001)==p)
    }

    @Test fun invalidInitialSample() {
        val f=PreviewMotionFilter(); f.update(Float.NaN,0f,1); close(f.update(40f,40f,100_000_001).pitch,0f)
    }

    @Test fun gapRecalibration() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); f.update(10f,10f,100_000_001); val p=f.update(90f,90f,1_000_000_001); close(p.pitch,0f); close(p.roll,0f)
    }

    @Test fun sampleRateIndependence() {
        fun measure(n:Int):Float { val f=PreviewMotionFilter(); f.update(0f,0f,1); repeat(n){f.update(20f,0f,1+200_000_000L*(it+1)/n)}; return f.current.pitch }; close(measure(5),measure(20))
    }

    @Test fun returnTowardsNeutral() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); val p=f.update(20f,0f,100_000_001); check(f.update(0f,0f,200_000_001).pitch<p.pitch)
    }

    @Test fun neutralPitchSettlesExactlyWithoutStoppingRoll() {
        val filter = PreviewMotionFilter()
        filter.update(0f, 0f, 1)
        filter.update(18f, 10f, 80_000_001)
        repeat(30) {
            filter.update(0f, 10f, 80_000_001L + (it + 1) * 20_000_000L)
        }
        check(filter.current.pitch == 0f)
        check(filter.current.roll > 9f)
        val settled = filter.current.pitch
        check(filter.update(0f, 10f, 700_000_001).pitch == settled)
    }

    @Test fun deliberateSmallNonNeutralTiltIsNotZeroed() {
        val filter = PreviewMotionFilter()
        filter.update(0f, 0f, 1)
        repeat(20) {
            filter.update(0.03f, 0f, 1L + (it + 1) * 20_000_000L)
        }
        check(filter.current.pitch in 0.02f..0.04f)
        check(filter.current.roll == 0f)
    }

    @Test fun newInstanceNeutral() {
        val f=PreviewMotionFilter(); f.update(0f,0f,1); f.update(20f,20f,100_000_001); close(PreviewMotionFilter().current.pitch,0f)
    }

    @Test fun invalidTimestamp() {
        val f=PreviewMotionFilter(); f.update(20f,20f,0); close(f.update(0f,0f,1).pitch,0f)
    }

    @Test fun equivalentAnglesAcrossWrapSettleLikeTheCenteredReference() {
        val wrapped = PreviewMotionFilter()
        val centered = PreviewMotionFilter()
        var at = 1_000_000_000L
        fun sample(wrappedPitch: Float, wrappedRoll: Float, pitch: Float, roll: Float) {
            val a = wrapped.update(wrappedPitch, wrappedRoll, at)
            val b = centered.update(pitch, roll, at)
            close(a.pitch, b.pitch, 0.0001f)
            close(a.roll, b.roll, 0.0001f)
            at += 16_000_000L
        }

        sample(179f, -179f, 0f, 0f)
        repeat(30) { sample(-179f, 178f, 2f, -3f) }
        repeat(30) { sample(178f, -177f, -1f, 2f) }
        repeat(100) { sample(179f, -179f, 0f, 0f) }
        assertEquals(PreviewTilt(), wrapped.current)
        assertEquals(PreviewTilt(), centered.current)
    }

    @Test fun exactGapRetainsAnchorButOneNanosecondOverReanchors() {
        fun afterGap(gap: Long): PreviewTilt {
            val filter = PreviewMotionFilter()
            filter.update(0f, 0f, 1)
            filter.update(10f, -10f, 50_000_001)
            return filter.update(12f, -12f, 50_000_001 + gap)
        }
        val exact = afterGap(500_000_000)
        assertTrue(exact.pitch > 10f)
        assertTrue(exact.roll < -10f)
        assertEquals(PreviewTilt(), afterGap(500_000_001))
    }

    @Test fun rejectedFrameCannotPostponeAbsoluteGapReset() {
        val filter = PreviewMotionFilter()
        filter.update(0f, 0f, 1)
        filter.update(10f, -10f, 50_000_001)
        assertNull(filter.updateOrNull(Float.NaN, 0f, 450_000_001))
        assertEquals(PreviewTilt(), filter.update(70f, -70f, 550_000_002))
        val next = filter.update(72f, -72f, 600_000_002)
        assertTrue(next.pitch in 0f..2f && next.pitch != 0f)
        assertTrue(next.roll in -2f..0f && next.roll != 0f)
    }
    @Test fun finiteExtremeSamplesKeepBothAxesBounded() {
        val filter = PreviewMotionFilter()
        val extremes = listOf(
            Float.MAX_VALUE to -Float.MAX_VALUE,
            -Float.MAX_VALUE to Float.MAX_VALUE,
            1.0e30f to -1.0e30f,
            -1.0e30f to 1.0e30f
        )
        repeat(128) { step ->
            val (pitch, roll) = extremes[step % extremes.size]
            val sample = requireNotNull(filter.updateOrNull(pitch, roll, 1 + step * 20_000_000L))
            check(sample.pitch.isFinite() && sample.pitch in -24f..24f)
            check(sample.roll.isFinite() && sample.roll in -24f..24f)
        }

        // A later real sample can still reset the frame after a long gap.
        check(filter.updateOrNull(12f, -8f, 4_000_000_001L) == PreviewTilt())
        val motion = filter.update(22f, -18f, 4_080_000_001L)
        check(motion.pitch > 0f && motion.roll < 0f)
    }
}
