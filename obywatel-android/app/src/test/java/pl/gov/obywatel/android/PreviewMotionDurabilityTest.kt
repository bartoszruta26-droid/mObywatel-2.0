// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import kotlin.math.sin
import kotlin.math.cos
import org.junit.Test

class PreviewMotionDurabilityTest {
    @Test fun thirtyMinuteStreamStaysFiniteAndBounded() {
        val filter = PreviewMotionFilter()
        filter.update(0f, 0f, 1L)
        repeat(90_000) { i ->
            val phase = i * 0.02
            val tilt = filter.update((sin(phase) * 80).toFloat(), (cos(phase) * 170).toFloat(),
                1L + (i + 1L) * 20_000_000L)
            check(tilt.pitch.isFinite() && tilt.pitch in -24f..24f)
            check(tilt.roll.isFinite() && tilt.roll in -24f..24f)
        }
    }

    @Test fun repeatedLifecycleCyclesNeverRetainOldCalibration() {
        val session = PreviewMotionSession()
        var starts = 0
        var stops = 0
        repeat(1_000) { i ->
            val time = 1L + i * 1_000_000_000L
            check(session.start { starts++; true })
            check(session.sample(30f, -45f, time) == PreviewTilt())
            check(session.sample(50f, -25f, time + 100_000_000L) != PreviewTilt())
            session.stop { stops++ }
            check(session.sample(60f, 20f, time + 200_000_000L) == null)
        }
        check(starts == 1_000 && stops == 1_000)
    }

    @Test fun stationaryInputDoesNotDrift() {
        val filter = PreviewMotionFilter()
        filter.update(42f, -73f, 1L)
        repeat(10_000) { i ->
            check(filter.update(42f, -73f, 1L + (i + 1L) * 20_000_000L) == PreviewTilt())
        }
    }

    @Test fun invalidBurstDoesNotCorruptCurrentState() {
        val filter = PreviewMotionFilter()
        filter.update(0f, 0f, 1L)
        val before = filter.update(15f, -20f, 100_000_001L)
        repeat(1_000) { i ->
            check(filter.update(Float.NaN, 0f, 200_000_001L + i * 20_000_000L) == before)
        }
        check(filter.update(40f, 40f, 25_000_000_001L) == PreviewTilt())
    }

    @Test fun failedUnregistrationStillClosesSession() {
        val session = PreviewMotionSession()
        session.start { true }
        session.sample(10f, 20f, 1L)
        check(runCatching { session.stop { error("test failure") } }.isFailure)
        check(session.sample(30f, 40f, 100_000_001L) == null)
        check(session.start { true })
        check(session.sample(45f, -45f, 200_000_001L) == PreviewTilt())
    }

    @Test fun rejectedStartDoesNotCreateCalibration() {
        val session = PreviewMotionSession()
        repeat(100) { check(!session.start { false }) }
        check(session.sample(20f, 30f, 1L) == null)
        check(session.start { true })
        check(session.sample(-40f, 80f, 100_000_001L) == PreviewTilt())
    }
    @Test fun queuedSamplesAcrossAThousandResumesDoNotReanchor() {
        val session = PreviewMotionSession()
        repeat(1_000) { cycle ->
            val start = 1_000_000_000L + cycle * 1_000_000_000L
            check(session.start(notBeforeNanos = start) { true })
            repeat(8) { offset ->
                check(session.sample(31f, -23f, start - 8L + offset) == null)
            }
            check(session.sample(-12f, 18f, start) == PreviewTilt())
            check(session.sample(-12f, 18f, start + 20_000_000L) == PreviewTilt())
            session.stop {}
        }
    }
    @Test fun outOfOrderStreamMatchesOrderedReferenceThroughScreenRotations() {
        val reference = PreviewMotionSession()
        val withRejectedFrames = PreviewMotionSession()
        check(reference.start { true })
        check(withRejectedFrames.start { true })
        repeat(6_000) { i ->
            val t = 20_000_000L * (i + 1)
            val rotation = PreviewDisplayRotation.entries[(i / 500) % 4]
            val pitch = (i % 70 - 35).toFloat()
            val roll = (i % 100 - 50).toFloat()
            val expected = checkNotNull(reference.sample(pitch, roll, t, rotation))
            check(withRejectedFrames.sample(pitch, roll, t, rotation) == expected)
            val alternate = PreviewDisplayRotation.entries[(rotation.ordinal + 1) % 4]
            check(withRejectedFrames.sample(80f, 85f, t, alternate) == null)
            check(withRejectedFrames.sample(-80f, -85f, t - 10_000_000L, alternate) == null)
            // This later malformed delivery must not supersede the clock of the next valid frame.
            check(withRejectedFrames.sample(Float.NaN, 0f, t + 50_000_000L, alternate) == null)
        }
    }

    @Test fun clockOutliersCannotChangeReferenceTrajectoryAcrossResumes() {
        val reference = PreviewMotionSession()
        val withClockOutliers = PreviewMotionSession()
        repeat(200) { cycle ->
            val start = 1_000_000_000L + cycle * 4_000_000_000L
            check(reference.start(notBeforeNanos = start) { true })
            check(withClockOutliers.start(notBeforeNanos = start) { true })
            repeat(60) { frame ->
                val t = start + frame * 20_000_000L
                val rotation = PreviewDisplayRotation.entries[(cycle + frame / 15) % 4]
                val stale = if (frame == 0) start - 1L else t - 20_000_000L
                val wrongRotation = PreviewDisplayRotation.entries[(rotation.ordinal + 1) % 4]
                check(withClockOutliers.sample(50f, -70f, stale, wrongRotation, receivedAtNanos = t + 3_000_000L) == null)
                check(withClockOutliers.sample(-60f, 90f, t + 5_000_000_000L, wrongRotation, receivedAtNanos = t + 3_000_000L) == null)

                val pitch = (frame % 23 - 11).toFloat()
                val roll = (frame % 31 - 15).toFloat()
                val expected = reference.sample(pitch, roll, t, rotation, receivedAtNanos = t + 3_000_000L)
                val actual = withClockOutliers.sample(pitch, roll, t, rotation, receivedAtNanos = t + 3_000_000L)
                check(expected != null && actual == expected)
                check(withClockOutliers.sensorState == PreviewSensorState.RECEIVING)
            }
            reference.stop {}
            withClockOutliers.stop {}
        }
    }

    @Test fun smallSkewDoesNotPauseMotionAcrossResumesOrScreenRotations() {
        val reference = PreviewMotionSession()
        val actual = PreviewMotionSession()
        repeat(60) { cycle ->
            val start = 1_000_000_000L + cycle * 4_000_000_000L
            check(reference.start(notBeforeNanos = start) { true })
            check(actual.start(notBeforeNanos = start) { true })
            repeat(60) { frame ->
                val t = start + frame * 20_000_000L
                val rotation = PreviewDisplayRotation.entries[(cycle + frame / 15) % 4]
                val pitch = (frame % 23 - 11).toFloat()
                val roll = (frame % 31 - 15).toFloat()
                val skewed = frame % 3 == 0
                val eventTime = if (skewed) t + (frame + 1L) * 4_000_000L else t
                val deliveryTime = if (skewed) t else t + 5_000_000L
                val expected = checkNotNull(reference.sample(pitch, roll, t, rotation))
                check(actual.sample(pitch, roll, eventTime, rotation, receivedAtNanos = deliveryTime) == expected)
                // A queued frame from before the effective time cannot reset the anchor.
                check(actual.sample(80f, -80f, t - 1L,
                    PreviewDisplayRotation.entries[(rotation.ordinal + 1) % 4],
                    receivedAtNanos = deliveryTime) == null)
            }
            reference.stop {}
            actual.stop {}
        }
    }

    @Test fun repeatedStreamInterruptionsReanchorWithoutReregistering() {
        val session = PreviewMotionSession()
        var registrations = 0
        check(session.start { registrations++; true })
        repeat(300) { cycle ->
            val start = 1_000_000_000L + cycle * 4_000_000_000L
            check(session.sample(25f, -20f, start, receivedAtNanos = start + 1L) == PreviewTilt())
            val next = start + 20_000_000L
            check(checkNotNull(session.sample(36f, -31f, next, receivedAtNanos = next + 1L)).pitch > 0f)
            val deadline = next + 1L + PREVIEW_STREAM_TIMEOUT_MILLIS * 1_000_000L
            check(session.streamTimeoutDelayMillis(deadline - 1L) == 1L)
            check(session.noteStreamTimeout(deadline))
            check(session.sensorState == PreviewSensorState.INTERRUPTED)
            check(session.sample(90f, -90f, deadline - 1L, receivedAtNanos = deadline + 1L) == null)
            check(!session.noteFirstSampleTimeout())
            check(session.start { error("interrupted stream must stay registered") })
        }
        check(registrations == 1)
        var unregistrations = 0
        session.stop { unregistrations++ }
        session.stop { unregistrations++ }
        check(unregistrations == 1)
    }
}
