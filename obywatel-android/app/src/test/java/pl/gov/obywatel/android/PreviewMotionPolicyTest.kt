// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewMotionPolicyTest {
    @Test fun motionIsRequestedByDefaultButRequiresAvailableEnvironment() {
        val startup = PreviewMotionEnvironment(allowed = false, resumed = false)
        assertTrue(DEFAULT_PREVIEW_MOTION_REQUESTED)
        assertFalse(startup.shouldClearRequest())
        assertFalse(startup.isActive(DEFAULT_PREVIEW_MOTION_REQUESTED))
        val ready = PreviewMotionEnvironment(allowed = true, resumed = true)
        assertTrue(ready.isActive(DEFAULT_PREVIEW_MOTION_REQUESTED))
        assertTrue(ready.isActive(true))
    }

    @Test fun confirmedSystemOptOutClearsRequestButPauseDoesNot() {
        assertTrue(PreviewMotionEnvironment(allowed = false, resumed = true).shouldClearRequest())
        assertFalse(PreviewMotionEnvironment(allowed = true, resumed = false).shouldClearRequest())
        assertFalse(PreviewMotionEnvironment(allowed = true, resumed = true).isActive(false))
    }

    @Test fun zeroScaleDisablesMotion() { assertFalse(isPreviewMotionAllowed(0f)) }
    @Test fun negativeZeroDisablesMotion() { assertFalse(isPreviewMotionAllowed(-0.0f)) }
    @Test fun negativeScaleDisablesMotion() { assertFalse(isPreviewMotionAllowed(-1f)) }
    @Test fun nanDisablesMotion() { assertFalse(isPreviewMotionAllowed(Float.NaN)) }
    @Test fun positiveInfinityDisablesMotion() { assertFalse(isPreviewMotionAllowed(Float.POSITIVE_INFINITY)) }
    @Test fun negativeInfinityDisablesMotion() { assertFalse(isPreviewMotionAllowed(Float.NEGATIVE_INFINITY)) }
    @Test fun halfScaleAllowsMotion() { assertTrue(isPreviewMotionAllowed(0.5f)) }
    @Test fun normalScaleAllowsMotion() { assertTrue(isPreviewMotionAllowed(1f)) }
    @Test fun largerFiniteScaleAllowsMotion() { assertTrue(isPreviewMotionAllowed(10f)) }
}
