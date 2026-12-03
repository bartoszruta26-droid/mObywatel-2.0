// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Test

class PreviewDisplayRotationTest {
    @Test fun naturalAxes() {
        check(PreviewDisplayRotation.NATURAL.x == PreviewAxis.X && PreviewDisplayRotation.NATURAL.y == PreviewAxis.Y)
    }

    @Test fun quarterTurnAxes() {
        check(PreviewDisplayRotation.QUARTER.x == PreviewAxis.Y && PreviewDisplayRotation.QUARTER.y == PreviewAxis.MINUS_X)
    }

    @Test fun halfTurnAxes() {
        check(PreviewDisplayRotation.HALF.x == PreviewAxis.MINUS_X && PreviewDisplayRotation.HALF.y == PreviewAxis.MINUS_Y)
    }

    @Test fun threeQuarterTurnAxes() {
        check(PreviewDisplayRotation.THREE_QUARTERS.x == PreviewAxis.MINUS_Y && PreviewDisplayRotation.THREE_QUARTERS.y == PreviewAxis.X)
    }

    @Test fun rotationChangeRecenters() {
        val s=PreviewMotionSession();s.start{true};s.sample(0f,0f,1);s.sample(15f,15f,100_000_001);check(s.sample(70f,-40f,200_000_001,PreviewDisplayRotation.QUARTER)==PreviewTilt())
    }

    @Test fun sameRotationKeepsAnchor() {
        val s=PreviewMotionSession();s.start{true};s.sample(20f,20f,1,PreviewDisplayRotation.QUARTER);check(s.sample(30f,20f,100_000_001,PreviewDisplayRotation.QUARTER)!!.pitch>0f)
    }

    @Test fun invalidRotationChangeDoesNotRecenter() {
        val s=PreviewMotionSession();s.start{true};s.sample(0f,0f,1);val p=s.sample(15f,15f,100_000_001);check(s.sample(Float.NaN,0f,200_000_001,PreviewDisplayRotation.QUARTER)==null);check(s.sample(15f,15f,300_000_001)!!.pitch>p!!.pitch)
    }

    @Test fun oldRotationChangeDoesNotRecenter() {
        val s=PreviewMotionSession();s.start{true};s.sample(0f,0f,1);val p=s.sample(15f,15f,100_000_001);check(s.sample(70f,-40f,90_000_001,PreviewDisplayRotation.QUARTER)==null);check(s.sample(15f,15f,125_000_001)!!.pitch>p!!.pitch)
    }

    @Test fun returnToOriginalRotationRecenters() {
        val s=PreviewMotionSession();s.start{true};s.sample(20f,20f,1,PreviewDisplayRotation.QUARTER);s.sample(30f,20f,100_000_001,PreviewDisplayRotation.QUARTER);check(s.sample(0f,0f,200_000_001)==PreviewTilt())
    }
}
