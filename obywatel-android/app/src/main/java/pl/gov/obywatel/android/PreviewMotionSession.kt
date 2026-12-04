// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal enum class PreviewSensorState { INACTIVE, UNAVAILABLE, AWAITING_SAMPLE, DELAYED, RECEIVING, INTERRUPTED }

internal const val PREVIEW_FIRST_SAMPLE_TIMEOUT_MILLIS = 2_000L
internal const val PREVIEW_STREAM_TIMEOUT_MILLIS = 2_000L
internal const val PREVIEW_MAX_FUTURE_SAMPLE_NANOS = 250_000_000L
internal const val PREVIEW_MAX_SAMPLE_AGE_NANOS = 500_000_000L

/** Owns a single main-thread sensor registration and discards events after cleanup. */
internal class PreviewMotionSession {
    private var filter: PreviewMotionFilter? = null
    private var sampleFloorNanos = 0L
    private var lastSampleReceiptNanos = 0L
    var sensorState = PreviewSensorState.INACTIVE
        private set

    fun start(notBeforeNanos: Long = 0L, register: () -> Boolean): Boolean {
        if (filter != null) return true
        if (!register()) {
            sensorState = PreviewSensorState.UNAVAILABLE
            return false
        }
        sampleFloorNanos = notBeforeNanos
        lastSampleReceiptNanos = 0L
        filter = PreviewMotionFilter()
        sensorState = PreviewSensorState.AWAITING_SAMPLE
        return true
    }

    /** Surface a delay without unregistering: a late valid sample still starts motion. */
    fun noteFirstSampleTimeout(): Boolean {
        if (sensorState != PreviewSensorState.AWAITING_SAMPLE) return false
        sensorState = PreviewSensorState.DELAYED
        return true
    }

    /** Negative before delivery, after cleanup, or for a regressed receipt clock. */
    private fun elapsedSinceReceipt(nowNanos: Long): Long =
        if (sensorState == PreviewSensorState.RECEIVING &&
            lastSampleReceiptNanos != 0L && nowNanos >= lastSampleReceiptNanos
        ) nowNanos - lastSampleReceiptNanos else -1L

    /** Null before delivery or after cleanup; round up to avoid an early timer firing. */
    fun streamTimeoutDelayMillis(nowNanos: Long): Long? {
        val elapsed = elapsedSinceReceipt(nowNanos)
        if (elapsed < 0L) return null
        val remainingNanos = PREVIEW_STREAM_TIMEOUT_MILLIS * 1_000_000L - elapsed
        return if (remainingNanos <= 0L) 0L else (remainingNanos + 999_999L) / 1_000_000L
    }

    /** Reset calibration, not registration. Ignore samples queued before the timeout. */
    fun noteStreamTimeout(nowNanos: Long): Boolean {
        if (elapsedSinceReceipt(nowNanos) < PREVIEW_STREAM_TIMEOUT_MILLIS * 1_000_000L) return false
        sampleFloorNanos = maxOf(sampleFloorNanos, nowNanos)
        filter = PreviewMotionFilter()
        lastSampleReceiptNanos = 0L
        sensorState = PreviewSensorState.INTERRUPTED
        return true
    }

    fun stop(unregister: () -> Unit) {
        sensorState = PreviewSensorState.INACTIVE
        lastSampleReceiptNanos = 0L
        if (filter == null) return
        filter = null
        unregister()
    }

    fun sample(
        pitch: Float, roll: Float, time: Long,
        displayRotation: PreviewDisplayRotation = PreviewDisplayRotation.NATURAL,
        receivedAtNanos: Long = 0L
    ): PreviewTilt? {
        // The sensor clock and elapsedRealtimeNanos share the same time base.
        // Tolerate small skew without moving the filter clock past delivery.
        val sampleTime = if (receivedAtNanos > 0L && time > receivedAtNanos) {
            if (time - receivedAtNanos > PREVIEW_MAX_FUTURE_SAMPLE_NANOS) return null
            receivedAtNanos
        } else {
            time
        }
        // A sensor message can be dispatched before an overdue main-thread timer.
        // Observe the same deadline here so queued samples cannot revive stale motion.
        if (receivedAtNanos > 0L) noteStreamTimeout(receivedAtNanos)
        if (sampleTime <= 0L || sampleTime < sampleFloorNanos) return null
        // A long-queued reading is not fresh motion, even if its timestamp is ordered.
        if (receivedAtNanos > 0L && receivedAtNanos - sampleTime > PREVIEW_MAX_SAMPLE_AGE_NANOS) return null
        val tilt = filter?.updateOrNull(pitch, roll, sampleTime, displayRotation) ?: return null
        lastSampleReceiptNanos = maxOf(lastSampleReceiptNanos, receivedAtNanos)
        sensorState = PreviewSensorState.RECEIVING
        return tilt
    }
}
