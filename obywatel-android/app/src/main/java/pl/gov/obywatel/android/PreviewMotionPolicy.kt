// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal const val DEFAULT_PREVIEW_MOTION_REQUESTED = false

internal fun isPreviewMotionAllowed(durationScale: Float): Boolean =
    durationScale.isFinite() && durationScale > 0f

internal enum class PreviewMotionObservation { NOT_RESUMED, OBSERVATION_UNAVAILABLE, SYSTEM_RESTRICTED, AVAILABLE }

internal data class PreviewMotionEnvironment(
    val allowed: Boolean,
    val resumed: Boolean,
    val observationAvailable: Boolean = true
) {
    val observation: PreviewMotionObservation
        get() = when {
            !resumed -> PreviewMotionObservation.NOT_RESUMED
            !observationAvailable -> PreviewMotionObservation.OBSERVATION_UNAVAILABLE
            !allowed -> PreviewMotionObservation.SYSTEM_RESTRICTED
            else -> PreviewMotionObservation.AVAILABLE
        }
    fun isActive(requested: Boolean): Boolean =
        requested && observation == PreviewMotionObservation.AVAILABLE
    // Stop safely on either a confirmed restriction or lost observation.
    // The reason remains distinguishable for diagnostics.
    fun shouldClearRequest(): Boolean = resumed && observation != PreviewMotionObservation.AVAILABLE
}

/** Unobservable system preference must not enable motion. */
internal fun observedPreviewMotionEnvironment(
    allowed: Boolean, resumed: Boolean, observationAvailable: Boolean
): PreviewMotionEnvironment = PreviewMotionEnvironment(allowed && observationAvailable, resumed, observationAvailable)
