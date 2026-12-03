// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import kotlin.math.abs
import kotlin.math.exp

internal data class PreviewTilt(val pitch: Float = 0f, val roll: Float = 0f)

/** Relative, bounded preview motion; timestamps are monotonic sensor nanoseconds. */
internal class PreviewMotionFilter {
    private var anchor = PreviewTilt()
    private var lastTimestamp = 0L
    private var anchorRotation = PreviewDisplayRotation.NATURAL
    var current = PreviewTilt()
        private set

    fun update(
        pitch: Float, roll: Float, timestampNanos: Long,
        displayRotation: PreviewDisplayRotation = PreviewDisplayRotation.NATURAL
    ): PreviewTilt = updateOrNull(pitch, roll, timestampNanos, displayRotation) ?: current

    /** Returns null for a rejected frame, so callers can skip publishing it. */
    fun updateOrNull(
        pitch: Float, roll: Float, timestampNanos: Long,
        displayRotation: PreviewDisplayRotation = PreviewDisplayRotation.NATURAL
    ): PreviewTilt? {
        if (!pitch.isFinite() || !roll.isFinite() || timestampNanos <= lastTimestamp) return null
        val elapsed = timestampNanos - lastTimestamp
        if (lastTimestamp == 0L || elapsed > 500_000_000L || displayRotation != anchorRotation) {
            anchorRotation = displayRotation
            anchor = PreviewTilt(pitch, roll)
            lastTimestamp = timestampNanos
            current = PreviewTilt()
            return current
        }
        lastTimestamp = timestampNanos
        val alpha = (1.0 - exp(-elapsed / 80_000_000.0)).toFloat()
        val targetPitch = relativeAngle(pitch, anchor.pitch).coerceIn(-24f, 24f)
        val targetRoll = relativeAngle(roll, anchor.roll).coerceIn(-24f, 24f)
        current = PreviewTilt(
            settleAxis(current.pitch, targetPitch, alpha),
            settleAxis(current.roll, targetRoll, alpha)
        )
        return current
    }

    private fun settleAxis(value: Float, target: Float, alpha: Float): Float {
        val next = value + alpha * (target - value)
        // Finish only a return to the exact neutral target. Small deliberate
        // tilts stay responsive; the two axes settle independently.
        return if (target == 0f && abs(next) < 0.05f) 0f else next
    }

    private fun relativeAngle(value: Float, origin: Float): Float {
        val delta = (value.toDouble() - origin.toDouble()) % 360.0
        return (((delta + 540.0) % 360.0) - 180.0).toFloat()
    }
}
