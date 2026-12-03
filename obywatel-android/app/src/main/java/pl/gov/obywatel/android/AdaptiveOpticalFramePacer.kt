// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlin.math.roundToLong

/** Frame-clock pacing shared by CPU relief, AGSL and the specular overlay. */
internal class AdaptiveOpticalFramePacer(refreshRate: Float, minimumIntervalNanos: Long = 0L) {
    private val rate = if (refreshRate.isFinite() && refreshRate > 0f)
        refreshRate.coerceIn(30f, 120f) else 60f
    private val displayInterval = (1_000_000_000.0 / rate).roundToLong()
    private val normalInterval = maxOf(displayInterval, minimumIntervalNanos)
    private var interval = normalInterval
    private var previousFrame: Long? = null
    private var lastUpdate: Long? = null
    private var slowFrames = 0
    private var stableFrames = 0

    fun onFrame(frameNanos: Long): Boolean {
        val previous = previousFrame
        if (previous != null && frameNanos <= previous) return false
        previousFrame = frameNanos
        if (previous != null) {
            val cost = frameNanos - previous
            if (cost > displayInterval * 1.45) {
                slowFrames++
                stableFrames = 0
            } else if (cost < displayInterval * 1.18) {
                stableFrames++
                slowFrames = (slowFrames - 1).coerceAtLeast(0)
            } else {
                stableFrames = 0
            }
            if (slowFrames >= 4) {
                interval = maxOf(normalInterval, 33_000_000L)
                slowFrames = 0
            }
            if (stableFrames >= 90) {
                interval = normalInterval
                stableFrames = 0
            }
        }
        // Select the nearest available display frame, not the next frame after
        // a rigid deadline. Sub-millisecond vsync jitter must not halve FPS.
        val tolerance = minOf(displayInterval / 2, interval / 2)
        val last = lastUpdate
        if (last == null || frameNanos - last >= interval - tolerance) {
            lastUpdate = frameNanos
            return true
        }
        return false
    }
}
