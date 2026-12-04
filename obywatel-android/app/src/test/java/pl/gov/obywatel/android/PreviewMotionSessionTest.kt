// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Test

class PreviewMotionSessionTest {
    @Test fun inactiveIgnoresSamples() {
        check(PreviewMotionSession().sample(1f,2f,1)==null)
    }

    @Test fun successfulRegistrationEnablesSamples() {
        val s=PreviewMotionSession();check(s.start{true});check(s.sample(10f,20f,1)==PreviewTilt())
    }

    @Test fun failedRegistrationIgnoresSamples() {
        val s=PreviewMotionSession();check(!s.start{false});check(s.sample(10f,20f,1)==null)
    }

    @Test fun duplicateStartDoesNotRegisterTwice() {
        val s=PreviewMotionSession(); var n=0; check(s.start{n++;true});check(s.start{n++;true});check(n==1)
    }

    @Test fun stopUnregistersOnlyOnce() {
        val s=PreviewMotionSession(); var n=0;s.start{true};s.stop{n++};s.stop{n++};check(n==1)
    }

    @Test fun failedRegistrationDoesNotUnregister() {
        val s=PreviewMotionSession();s.start{false};s.stop{error("unregister after failed register")}
    }

    @Test fun queuedSamplesAfterStopIgnored() {
        val s=PreviewMotionSession();s.start{true};s.sample(0f,0f,1);s.stop{};check(s.sample(5f,5f,100_000_001)==null)
    }

    @Test fun resumeHasFreshAnchor() {
        val s=PreviewMotionSession();s.start{true};s.sample(0f,0f,1);s.sample(10f,10f,100_000_001);s.stop{};s.start{true};check(s.sample(45f,35f,200_000_001)==PreviewTilt())
    }

    @Test fun retryAfterFalseRegistration() {
        val s=PreviewMotionSession();check(!s.start{false});check(s.start{true});check(s.sample(45f,35f,1)==PreviewTilt())
    }

    @Test fun stopClosesSessionBeforeUnregister() {
        val s=PreviewMotionSession();s.start{true};s.stop{check(s.sample(0f,0f,1)==null)}
    }
    @Test fun staleSampleDoesNotBecomeTheFirstAnchor() {
        val session = PreviewMotionSession()
        check(session.start(notBeforeNanos = 100_000_000L) { true })
        check(session.sample(20f, -20f, 99_999_999L) == null)
        check(session.sample(3f, 4f, 100_000_000L) == PreviewTilt())
        check(session.sample(3f, 4f, 120_000_000L) == PreviewTilt())
    }

    @Test fun resumeRejectsAnOlderDeliveryBeforeAnchoring() {
        val session = PreviewMotionSession()
        check(session.start(notBeforeNanos = 100_000_000L) { true })
        check(session.sample(12f, 16f, 120_000_000L) == PreviewTilt())
        session.stop {}
        check(session.start(notBeforeNanos = 300_000_000L) { true })
        check(session.sample(-35f, 24f, 210_000_000L) == null)
        check(session.sample(1f, 2f, 315_000_000L) == PreviewTilt())
        val tilt = checkNotNull(session.sample(10f, 2f, 340_000_000L))
        check(tilt.pitch > 0f && tilt.roll == 0f)
    }

    @Test fun duplicateStartDoesNotMoveTheSampleFloor() {
        val session = PreviewMotionSession()
        check(session.start(notBeforeNanos = 100_000_000L) { true })
        check(session.start(notBeforeNanos = 200_000_000L) { error("duplicate registration") })
        check(session.sample(1f, 2f, 110_000_000L) == PreviewTilt())
    }
    @Test fun nonIncreasingSamplesAreNotPublishedToThePreview() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(0f, 0f, 10_000_000L) == PreviewTilt())
        val tilt = checkNotNull(session.sample(20f, -15f, 110_000_000L))
        check(tilt != PreviewTilt())
        // Even a claimed display rotation must not let an old frame through.
        check(session.sample(-60f, 45f, 100_000_000L, PreviewDisplayRotation.QUARTER) == null)
        check(session.sample(-60f, 45f, 110_000_000L) == null)
        val next = checkNotNull(session.sample(20f, -15f, 130_000_000L))
        check(next.pitch > tilt.pitch && next.roll < tilt.roll)
    }

    @Test fun malformedSamplesAreNotPublishedOrCountedAsElapsedTime() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(Float.NaN, 0f, 20_000_000L) == null)
        check(session.sample(10f, 20f, 30_000_000L) == PreviewTilt())
        check(session.sample(20f, Float.POSITIVE_INFINITY, 900_000_000L) == null)
        val next = checkNotNull(session.sample(20f, 20f, 130_000_000L))
        check(next.pitch > 0f && next.roll == 0f)
    }
    @Test fun registrationDoesNotProveSensorDelivery() {
        val session = PreviewMotionSession()
        check(session.sensorState == PreviewSensorState.INACTIVE)
        check(session.start(notBeforeNanos = 100_000_000L) { true })
        check(session.sensorState == PreviewSensorState.AWAITING_SAMPLE)
        check(session.sample(18f, 4f, 99_999_999L) == null)
        check(session.sample(Float.NaN, 4f, 100_000_000L) == null)
        check(session.sensorState == PreviewSensorState.AWAITING_SAMPLE)
        check(session.sample(18f, 4f, 101_000_000L) == PreviewTilt())
        check(session.sensorState == PreviewSensorState.RECEIVING)
    }

    @Test fun newRegistrationWaitsAgainAfterCleanup() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(10f, 20f, 1L) != null)
        check(session.sensorState == PreviewSensorState.RECEIVING)
        session.stop {
            check(session.sensorState == PreviewSensorState.INACTIVE)
            check(session.sample(30f, 40f, 2L) == null)
        }
        check(session.start(notBeforeNanos = 6_000_000L) { true })
        check(session.sensorState == PreviewSensorState.AWAITING_SAMPLE)
    }

    @Test fun declinedRegistrationIsNotDisplayedAsWaiting() {
        val session = PreviewMotionSession()
        check(!session.start { false })
        check(session.sensorState == PreviewSensorState.UNAVAILABLE)
        check(session.sample(10f, 20f, 1L) == null)
        session.stop { error("no listener registered") }
        check(session.sensorState == PreviewSensorState.INACTIVE)
    }

    @Test fun duplicateStartDoesNotResetDeliveryStatus() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(0f, 0f, 10L) != null)
        check(session.start { error("duplicate listener") })
        check(session.sensorState == PreviewSensorState.RECEIVING)
    }

    @Test fun delayedFirstSampleKeepsTheRegistrationAndDoesNotAdvanceTheFloor() {
        val session = PreviewMotionSession()
        check(session.start(notBeforeNanos = 100_000_000L) { true })
        check(session.noteFirstSampleTimeout())
        check(session.sensorState == PreviewSensorState.DELAYED)
        check(!session.noteFirstSampleTimeout())
        check(session.start { error("delay must not re-register") })

        check(session.sample(50f, 60f, 99_999_999L) == null)
        check(session.sample(Float.NaN, 20f, 3_000_000_000L) == null)
        check(session.sensorState == PreviewSensorState.DELAYED)
        check(session.sample(-14f, 16f, 3_010_000_000L) == PreviewTilt())
        check(session.sensorState == PreviewSensorState.RECEIVING)
    }

    @Test fun elapsedStartupWarningCannotOverrideReceivedSamples() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(1f, 2f, 100_000_001L) == PreviewTilt())
        check(!session.noteFirstSampleTimeout())
        check(session.sensorState == PreviewSensorState.RECEIVING)
    }

    @Test fun elapsedStartupWarningCannotReviveFailedOrStoppedSession() {
        val session = PreviewMotionSession()
        check(!session.noteFirstSampleTimeout())
        check(!session.start { false })
        check(!session.noteFirstSampleTimeout())
        check(session.sensorState == PreviewSensorState.UNAVAILABLE)
        check(session.start { true })
        check(session.noteFirstSampleTimeout())
        session.stop {}
        check(!session.noteFirstSampleTimeout())
        check(session.sensorState == PreviewSensorState.INACTIVE)
        check(session.start { true })
        check(session.sensorState == PreviewSensorState.AWAITING_SAMPLE)
    }

    @Test fun futureFrameDoesNotStartDeliveryOrMoveCalibration() {
        val session = PreviewMotionSession()
        check(session.start(notBeforeNanos = 9_000_000_000L) { true })
        check(session.sample(30f, -30f, Long.MAX_VALUE, receivedAtNanos = 9_100_000_000L) == null)
        check(session.sensorState == PreviewSensorState.AWAITING_SAMPLE)
        check(session.sample(1f, 4f, 9_110_000_000L, receivedAtNanos = 9_130_000_000L) == PreviewTilt())
        check(session.sensorState == PreviewSensorState.RECEIVING)
    }

    @Test fun futureFrameCannotFreezeAnAlreadyMovingPreview() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(0f, 0f, 1_000_000_000L, receivedAtNanos = 1_020_000_000L) == PreviewTilt())
        val moving = checkNotNull(session.sample(10f, 0f, 1_100_000_000L, receivedAtNanos = 1_120_000_000L))
        check(moving.pitch > 0f)
        check(session.sample(-90f, -90f, 11_000_000_000L, receivedAtNanos = 1_130_000_000L) == null)
        val next = checkNotNull(session.sample(10f, 0f, 1_140_000_000L, receivedAtNanos = 1_145_000_000L))
        check(next.pitch > moving.pitch && next.roll == 0f)
    }

    @Test fun toleratedFutureStampCannotBlockNextValidFrame() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(0f, 0f, 1_000_000_000L, receivedAtNanos = 1_000_000_000L) == PreviewTilt())
        val first = checkNotNull(session.sample(10f, 0f, 1_230_000_000L, receivedAtNanos = 1_030_000_000L))
        val next = checkNotNull(session.sample(10f, 0f, 1_040_000_000L, receivedAtNanos = 1_045_000_000L))
        check(first.pitch > 0f && next.pitch > first.pitch)
    }

    @Test fun toleranceBoundaryMatchesOnTimeReference() {
        val expected = PreviewMotionSession()
        val actual = PreviewMotionSession()
        check(expected.start { true })
        check(actual.start { true })
        check(expected.sample(1f, 2f, 1_010_000_000L) == PreviewTilt())
        check(actual.sample(1f, 2f, 1_260_000_000L, receivedAtNanos = 1_010_000_000L) == PreviewTilt())
        check(actual.sample(-80f, 75f, 1_280_000_001L, receivedAtNanos = 1_030_000_000L) == null)
        val next = checkNotNull(expected.sample(12f, -5f, 1_020_000_000L))
        check(actual.sample(12f, -5f, 1_020_000_000L, receivedAtNanos = 1_030_000_000L) == next)
    }

    @Test fun smallClockSkewAndOrdinaryDeliveryLatencyRemainUsable() {
        val session = PreviewMotionSession()
        check(session.start(notBeforeNanos = 1_000_000_000L) { true })
        check(session.sample(3f, 4f, 1_110_000_000L, receivedAtNanos = 1_100_000_000L) == PreviewTilt())
        check(session.sample(5f, 4f, 1_190_000_000L, receivedAtNanos = 1_290_000_000L) != null)
    }

    @Test fun activeStreamTimesOutOnceThenFreshSampleReanchors() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(0f, 0f, 1_000_000_000L, receivedAtNanos = 1_000_000_000L) == PreviewTilt())
        check(checkNotNull(session.sample(15f, 0f, 1_100_000_000L, receivedAtNanos = 1_100_000_000L)).pitch > 0f)
        check(session.streamTimeoutDelayMillis(3_099_999_999L) == 1L)
        check(!session.noteStreamTimeout(3_099_999_999L))
        check(session.streamTimeoutDelayMillis(3_100_000_000L) == 0L)
        check(session.noteStreamTimeout(3_100_000_000L))
        check(session.sensorState == PreviewSensorState.INTERRUPTED)
        check(!session.noteStreamTimeout(3_100_000_000L))
        check(session.streamTimeoutDelayMillis(3_100_000_000L) == null)
        check(session.sample(30f, 20f, 3_099_999_999L, receivedAtNanos = 3_120_000_000L) == null)
        check(session.sample(12f, -8f, 3_120_000_000L, receivedAtNanos = 3_121_000_000L) == PreviewTilt())
        check(session.sensorState == PreviewSensorState.RECEIVING)
    }

    @Test fun usableFramesExtendDeadlineButOutliersDoNot() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.streamTimeoutDelayMillis(100_000_000L) == null)
        check(session.sample(0f, 0f, 1_000_000_000L, receivedAtNanos = 1_000_000_000L) == PreviewTilt())
        check(session.sample(1f, 2f, 2_950_000_000L, receivedAtNanos = 2_960_000_000L) != null)
        check(session.streamTimeoutDelayMillis(3_000_000_000L) == 1_960L)
        check(session.sample(Float.NaN, 2f, 3_000_000_000L, receivedAtNanos = 3_100_000_000L) == null)
        check(session.sample(1f, 2f, 20_000_000_000L, receivedAtNanos = 4_900_000_000L) == null)
        check(session.noteStreamTimeout(4_960_000_000L))
    }

    @Test fun streamWatchDoesNotSurvivePauseOrMissingStartup() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.noteFirstSampleTimeout())
        check(session.streamTimeoutDelayMillis(3_000_000_000L) == null)
        check(!session.noteStreamTimeout(3_000_000_000L))
        check(session.sample(0f, 0f, 3_100_000_000L, receivedAtNanos = 3_100_000_000L) == PreviewTilt())
        session.stop {}
        check(!session.noteStreamTimeout(6_000_000_000L))
        check(session.streamTimeoutDelayMillis(6_000_000_000L) == null)
        check(session.start(notBeforeNanos = 7_000_000_000L) { true })
        check(!session.noteStreamTimeout(8_000_000_000L))
        check(session.sensorState == PreviewSensorState.AWAITING_SAMPLE)
    }

    @Test fun delayedTimerCannotLetBackloggedFrameExtendAnExpiredStream() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(0f, 0f, 1_000_000_000L, receivedAtNanos = 1_000_000_000L) == PreviewTilt())
        check(checkNotNull(session.sample(15f, 0f, 1_100_000_000L, receivedAtNanos = 1_100_000_000L)).pitch > 0f)

        // The main queue dispatches the sensor message before its timeout callback.
        org.junit.Assert.assertNull(session.sample(32f, 12f, 1_140_000_000L, receivedAtNanos = 3_120_000_000L))
        org.junit.Assert.assertEquals(PreviewSensorState.INTERRUPTED, session.sensorState)
        org.junit.Assert.assertFalse(session.noteStreamTimeout(3_130_000_000L))
        org.junit.Assert.assertNull(session.sample(40f, 40f, 3_119_999_999L, receivedAtNanos = 3_135_000_000L))
        org.junit.Assert.assertEquals(PreviewTilt(),
            session.sample(8f, -12f, 3_140_000_000L, receivedAtNanos = 3_145_000_000L))
        org.junit.Assert.assertEquals(PreviewSensorState.RECEIVING, session.sensorState)
    }

    @Test fun sampleOneNanosecondBeforeStreamDeadlineIsNotInterrupted() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(0f, 0f, 1_000_000_000L, receivedAtNanos = 1_000_000_000L) == PreviewTilt())
        org.junit.Assert.assertNotNull(
            session.sample(1f, 1f, 2_990_000_000L, receivedAtNanos = 2_999_999_999L))
        org.junit.Assert.assertEquals(PreviewSensorState.RECEIVING, session.sensorState)
        org.junit.Assert.assertEquals(2_000L, session.streamTimeoutDelayMillis(2_999_999_999L))
    }

    @Test fun delayedFramesCannotKeepOldMotionAliveBeforeStreamDeadline() {
        val session = PreviewMotionSession()
        check(session.start { true })
        check(session.sample(0f, 0f, 1_000_000_000L, receivedAtNanos = 1_000_000_000L) == PreviewTilt())
        check(checkNotNull(session.sample(14f, 0f, 1_100_000_000L, receivedAtNanos = 1_100_000_000L)).pitch > 0f)

        // These frames are ordered, but queued too long to represent current motion.
        repeat(30) { i ->
            org.junit.Assert.assertNull(session.sample(36f, 22f,
                1_110_000_000L + i * 10_000_000L,
                receivedAtNanos = 1_810_000_000L + i * 25_000_000L))
        }
        org.junit.Assert.assertEquals(1L, session.streamTimeoutDelayMillis(3_099_999_999L))
        org.junit.Assert.assertTrue(session.noteStreamTimeout(3_100_000_000L))
        org.junit.Assert.assertEquals(PreviewSensorState.INTERRUPTED, session.sensorState)
        org.junit.Assert.assertEquals(PreviewTilt(),
            session.sample(4f, -2f, 3_120_000_000L, receivedAtNanos = 3_135_000_000L))
    }

    @Test fun sampleAgeLimitAlsoAppliesBeforeStartupCalibration() {
        val session = PreviewMotionSession()
        check(session.start { true })
        org.junit.Assert.assertNull(session.sample(-23f, 6f, 1_000_000_000L, receivedAtNanos = 1_500_000_001L))
        org.junit.Assert.assertEquals(PreviewSensorState.AWAITING_SAMPLE, session.sensorState)
        org.junit.Assert.assertEquals(PreviewTilt(),
            session.sample(15f, 12f, 1_015_000_000L, receivedAtNanos = 1_515_000_000L))
        org.junit.Assert.assertEquals(PreviewSensorState.RECEIVING, session.sensorState)
    }
}
