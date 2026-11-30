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
        require(columns > 0 && rows > 0 && values.size == columns * rows)
        val weights = intArrayOf(1, 2, 1, 2, 4, 2, 1, 2, 1)
        val output = FloatArray(values.size)
        for (y in 0 until rows) {
            for (x in 0 until columns) {
                var sum = 0f
                var weightSum = 0f
                var k = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val sx = (x + dx).coerceIn(0, columns - 1)
                        val sy = (y + dy).coerceIn(0, rows - 1)
                        val weight = weights[k++].toFloat()
                        sum += values[sy * columns + sx] * weight
                        weightSum += weight
                    }
                }
                output[y * columns + x] = sum / weightSum
            }
        }
        return output
    }
}
