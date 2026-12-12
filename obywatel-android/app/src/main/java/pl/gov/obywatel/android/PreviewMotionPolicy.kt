// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal const val DEFAULT_PREVIEW_MOTION_REQUESTED = true

internal fun isPreviewMotionAllowed(durationScale: Float): Boolean =
    durationScale.isFinite() && durationScale > 0f

internal data class PreviewMotionEnvironment(
    val allowed: Boolean,
    val resumed: Boolean,
    val readAvailable: Boolean = true,
    val observationAvailable: Boolean = true
) {
    fun isActive(requested: Boolean): Boolean = requested && allowed && readAvailable && resumed
    // A read failure is not an explicit user opt-out. Keep the requested state for recovery.
    fun shouldClearRequest(): Boolean = resumed && readAvailable && !allowed
}

/** A failed observer registration does not invalidate a successful independent read. */
internal fun observedPreviewMotionEnvironment(
    allowed: Boolean, resumed: Boolean, observationAvailable: Boolean, readAvailable: Boolean = true
): PreviewMotionEnvironment = PreviewMotionEnvironment(allowed && readAvailable, resumed,
    readAvailable, observationAvailable)

/** Observer failure is a diagnostic warning, not a system motion restriction. */
internal fun recordPreviewMotionObserverRegistration(registered: Boolean, log: DiagnosticBuffer = AppDiagnostics.log) {
    log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.APP, DiagnosticProtocol.NONE,
        DiagnosticStage.MOTION_OBSERVER_REGISTRATION,
        if (registered) DiagnosticOutcome.OK else DiagnosticOutcome.ERROR,
        error = if (registered) null else DiagnosticError.CONFIGURATION)
}
