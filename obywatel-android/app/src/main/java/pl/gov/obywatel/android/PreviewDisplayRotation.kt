// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal enum class PreviewAxis { X, Y, MINUS_X, MINUS_Y }

/** Sensor axes for each rotation from the device's natural display orientation. */
internal enum class PreviewDisplayRotation(val x: PreviewAxis, val y: PreviewAxis) {
    NATURAL(PreviewAxis.X, PreviewAxis.Y),
    QUARTER(PreviewAxis.Y, PreviewAxis.MINUS_X),
    HALF(PreviewAxis.MINUS_X, PreviewAxis.MINUS_Y),
    THREE_QUARTERS(PreviewAxis.MINUS_Y, PreviewAxis.X)
}
