// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import kotlin.math.sqrt

/** Reject malformed rotation vectors before passing them to the Android matrix API. */
internal fun isUsablePreviewRotationVector(values: FloatArray): Boolean =
    acceptedPreviewRotationNormSquared(values).isFinite()

/** Write a unit quaternion into a caller-owned buffer; rejected samples leave it unchanged. */
internal fun normalizePreviewRotationVector(values: FloatArray, output: FloatArray): Boolean {
    if (output.size < 4) return false
    val normSquared = acceptedPreviewRotationNormSquared(values)
    if (!normSquared.isFinite()) return false

    // Three-component events imply a non-negative scalar. A slightly oversized
    // implicit vector is treated as a half-turn, not as a non-unit quaternion.
    val hasScalar = values.size >= 4
    val inverseNorm = if (hasScalar || normSquared > 1.0) 1.0 / sqrt(normSquared) else 1.0
    val scalar = if (hasScalar) values[3] * inverseNorm else sqrt((1.0 - normSquared).coerceAtLeast(0.0))
    for (i in 0..2) output[i] = (values[i] * inverseNorm).toFloat()
    output[3] = scalar.toFloat()
    return true
}

private fun acceptedPreviewRotationNormSquared(values: FloatArray): Double {
    if (values.size < 3) return Double.NaN
    val count = minOf(values.size, 4)
    var normSquared = 0.0
    for (i in 0 until count) {
        val component = values[i].toDouble()
        if (!component.isFinite()) return Double.NaN
        normSquared += component * component
    }
    // A fifth element describes accuracy, not the rotation, and is intentionally ignored.
    if (normSquared > 1.05 || (count == 4 && normSquared < 0.95)) return Double.NaN
    return normSquared
}

/** Clamp round-off only; Android's 3x3 orientation conversion applies asin(-matrix[7]). */
internal fun clampPreviewPitchSine(matrix: FloatArray): Boolean {
    if (matrix.size != 9) return false
    val term = matrix[7]
    // 2e-6 covers floating-point accumulation, not materially invalid input.
    if (!term.isFinite() || term < -1.000002f || term > 1.000002f) return false
    matrix[7] = term.coerceIn(-1f, 1f)
    return true
}
