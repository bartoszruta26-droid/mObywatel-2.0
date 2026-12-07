// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal fun isPreviewMotionAllowed(durationScale: Float): Boolean =
    durationScale.isFinite() && durationScale > 0f

internal data class PreviewMotionEnvironment(val allowed: Boolean, val resumed: Boolean) {
    fun isActive(requested: Boolean): Boolean = requested && allowed && resumed
}

/** Unobservable system preference must not enable motion. */
internal fun observedPreviewMotionEnvironment(
    allowed: Boolean, resumed: Boolean, observationAvailable: Boolean
): PreviewMotionEnvironment = PreviewMotionEnvironment(allowed && observationAvailable, resumed)
