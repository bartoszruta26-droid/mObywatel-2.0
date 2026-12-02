// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

/**
 * Operacje na mapie wysokości generowanej bezpośrednio z warstwy graficznej.
 * Najpierw kwantyzujemy luminancję do 4/6/8 bitów, następnie wygładzamy
 * sąsiedztwo filtrem Gaussa 3x3 przed obliczeniem pochodnych Sobela.
 */
internal object CredentialReliefMap {
    fun quantizeLuminance(value: Float, bitDepth: Int): Float {
        val levels = (1 shl bitDepth.coerceIn(4, 8)) - 1
        return kotlin.math.floor(value.coerceIn(0f, 1f) * levels + 0.5f) / levels
    }

    fun gaussianSmooth(values: FloatArray, columns: Int, rows: Int): FloatArray {
        require(columns > 0 && rows > 0 && values.size.toLong() == columns.toLong() * rows)
        // The separable [1, 2, 1]/4 kernel preserves the original 3x3 Gaussian
        // weights and clamped edges, with six rather than nine samples per cell.
        val horizontal = FloatArray(values.size)
        val output = FloatArray(values.size)
        for (y in 0 until rows) {
            val offset = y * columns
            for (x in 0 until columns) {
                val left = (x - 1).coerceAtLeast(0)
                val right = (x + 1).coerceAtMost(columns - 1)
                horizontal[offset + x] = (values[offset + left] +
                    2f * values[offset + x] + values[offset + right]) * 0.25f
            }
        }
        for (y in 0 until rows) {
            val above = (y - 1).coerceAtLeast(0) * columns
            val offset = y * columns
            val below = (y + 1).coerceAtMost(rows - 1) * columns
            for (x in 0 until columns) {
                output[offset + x] = (horizontal[above + x] +
                    2f * horizontal[offset + x] + horizontal[below + x]) * 0.25f
            }
        }
        return output
    }
}
