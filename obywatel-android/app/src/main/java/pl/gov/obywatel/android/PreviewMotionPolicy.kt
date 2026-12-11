// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal const val DEFAULT_PREVIEW_MOTION_REQUESTED = false

internal fun isPreviewMotionAllowed(durationScale: Float): Boolean =
    durationScale.isFinite() && durationScale > 0f

internal enum class PreviewMotionAvailability {
    NOT_RESUMED, OBSERVATION_UNAVAILABLE, SYSTEM_RESTRICTED, AVAILABLE
}

internal data class PreviewMotionEnvironment(
    val allowed: Boolean,
    val resumed: Boolean,
    val observationAvailable: Boolean = true
) {
    val availability: PreviewMotionAvailability
        get() = when {
            !resumed -> PreviewMotionAvailability.NOT_RESUMED
            !observationAvailable -> PreviewMotionAvailability.OBSERVATION_UNAVAILABLE
            !allowed -> PreviewMotionAvailability.SYSTEM_RESTRICTED
            else -> PreviewMotionAvailability.AVAILABLE
        }

    fun isActive(requested: Boolean): Boolean = requested && allowed && resumed
    // The initial, not-yet-resumed observer state is not a user opt-out.
    fun shouldClearRequest(): Boolean = resumed && !allowed
}

/** Unobservable system preference must not enable motion. */
internal fun observedPreviewMotionEnvironment(
    allowed: Boolean, resumed: Boolean, observationAvailable: Boolean
): PreviewMotionEnvironment = PreviewMotionEnvironment(allowed && observationAvailable, resumed, observationAvailable)
