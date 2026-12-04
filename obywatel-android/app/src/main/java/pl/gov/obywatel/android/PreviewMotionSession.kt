// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal enum class PreviewSensorState { INACTIVE, UNAVAILABLE, AWAITING_SAMPLE, DELAYED, RECEIVING }

internal const val PREVIEW_FIRST_SAMPLE_TIMEOUT_MILLIS = 2_000L
internal const val PREVIEW_MAX_FUTURE_SAMPLE_NANOS = 250_000_000L

/** Owns a single main-thread sensor registration and discards events after cleanup. */
internal class PreviewMotionSession {
    private var filter: PreviewMotionFilter? = null
    private var sampleFloorNanos = 0L
    var sensorState = PreviewSensorState.INACTIVE
        private set

    fun start(notBeforeNanos: Long = 0L, register: () -> Boolean): Boolean {
        if (filter != null) return true
        if (!register()) {
            sensorState = PreviewSensorState.UNAVAILABLE
            return false
        }
        sampleFloorNanos = notBeforeNanos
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

    fun stop(unregister: () -> Unit) {
        sensorState = PreviewSensorState.INACTIVE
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
        if (sampleTime < sampleFloorNanos) return null
        val tilt = filter?.updateOrNull(pitch, roll, sampleTime, displayRotation) ?: return null
        if (sensorState == PreviewSensorState.AWAITING_SAMPLE || sensorState == PreviewSensorState.DELAYED) {
            sensorState = PreviewSensorState.RECEIVING
        }
        return tilt
    }
}
