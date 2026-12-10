// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal const val DEFAULT_PREVIEW_MOTION_REQUESTED = false

internal fun isPreviewMotionAllowed(durationScale: Float): Boolean =
    durationScale.isFinite() && durationScale > 0f

internal data class PreviewMotionEnvironment(val allowed: Boolean, val resumed: Boolean) {
    fun isActive(requested: Boolean): Boolean = requested && allowed && resumed
    // The initial, not-yet-resumed observer state is not a user opt-out.
    fun shouldClearRequest(): Boolean = resumed && !allowed
}

/** Unobservable system preference must not enable motion. */
internal fun observedPreviewMotionEnvironment(
    allowed: Boolean, resumed: Boolean, observationAvailable: Boolean
): PreviewMotionEnvironment = PreviewMotionEnvironment(allowed && observationAvailable, resumed)
