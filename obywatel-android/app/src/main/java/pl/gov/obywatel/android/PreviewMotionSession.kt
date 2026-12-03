// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal enum class PreviewSensorState { INACTIVE, UNAVAILABLE, AWAITING_SAMPLE, RECEIVING }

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

    fun stop(unregister: () -> Unit) {
        sensorState = PreviewSensorState.INACTIVE
        if (filter == null) return
        filter = null
        unregister()
    }

    fun sample(
        pitch: Float, roll: Float, time: Long,
        displayRotation: PreviewDisplayRotation = PreviewDisplayRotation.NATURAL
    ): PreviewTilt? {
        if (time < sampleFloorNanos) return null
        val tilt = filter?.updateOrNull(pitch, roll, time, displayRotation) ?: return null
        if (sensorState == PreviewSensorState.AWAITING_SAMPLE) {
            sensorState = PreviewSensorState.RECEIVING
        }
        return tilt
    }
}
