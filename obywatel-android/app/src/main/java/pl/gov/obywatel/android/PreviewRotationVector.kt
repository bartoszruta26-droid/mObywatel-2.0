// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Reject malformed rotation vectors before passing them to the Android matrix API. */
internal fun isUsablePreviewRotationVector(values: FloatArray): Boolean {
    if (values.size < 3) return false
    val count = minOf(values.size, 4)
    var normSquared = 0.0
    for (i in 0 until count) {
        val component = values[i].toDouble()
        if (!component.isFinite()) return false
        normSquared += component * component
    }
    // Three-component vectors omit the scalar; four-component quaternions must be near unit length.
    // A fifth element describes accuracy, not the rotation, and is intentionally ignored.
    return normSquared <= 1.05 && (count == 3 || normSquared >= 0.95)
}
