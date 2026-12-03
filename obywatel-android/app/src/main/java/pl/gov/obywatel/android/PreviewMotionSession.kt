// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Owns a single main-thread sensor registration and discards events after cleanup. */
internal class PreviewMotionSession {
    private var filter: PreviewMotionFilter? = null
    private var sampleFloorNanos = 0L

    fun start(notBeforeNanos: Long = 0L, register: () -> Boolean): Boolean {
        if (filter != null) return true
        if (!register()) return false
        sampleFloorNanos = notBeforeNanos
        filter = PreviewMotionFilter()
        return true
    }

    fun stop(unregister: () -> Unit) {
        if (filter == null) return
        filter = null
        unregister()
    }

    fun sample(
        pitch: Float, roll: Float, time: Long,
        displayRotation: PreviewDisplayRotation = PreviewDisplayRotation.NATURAL
    ): PreviewTilt? {
        if (time < sampleFloorNanos) return null
        return filter?.updateOrNull(pitch, roll, time, displayRotation)
    }
}
