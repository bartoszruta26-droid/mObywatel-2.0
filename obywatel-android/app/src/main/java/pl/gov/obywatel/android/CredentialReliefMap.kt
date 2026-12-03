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

    /** Precompute unit normals once per height map, rather than once per rendered frame. */
    fun unitNormals(heights: FloatArray, columns: Int, rows: Int, strength: Float): FloatArray {
        require(columns > 0 && rows > 0 && heights.size.toLong() == columns.toLong() * rows)
        require(heights.size <= Int.MAX_VALUE / 3)
        val normals = FloatArray(heights.size * 3)
        val gain = if (strength.isFinite()) strength.coerceAtLeast(0f) else 0f
        if (gain == 0f) {
            for (i in heights.indices) normals[i * 3 + 2] = 1f
            return normals
        }
        fun heightAt(x: Int, y: Int): Float =
            heights[y.coerceIn(0, rows - 1) * columns + x.coerceIn(0, columns - 1)]
        for (y in 0 until rows) for (x in 0 until columns) {
            val a = heightAt(x - 1, y - 1)
            val b = heightAt(x, y - 1)
            val c = heightAt(x + 1, y - 1)
            val d = heightAt(x - 1, y)
            val e = heightAt(x + 1, y)
            val f = heightAt(x - 1, y + 1)
            val g = heightAt(x, y + 1)
            val h = heightAt(x + 1, y + 1)
            val gx = -a + c - 2f * d + 2f * e - f + h
            val gy = -a - 2f * b - c + f + 2f * g + h
            val nx = (-gx * 1.8f * gain).coerceIn(-1.4f, 1.4f)
            val ny = (-gy * 1.8f * gain).coerceIn(-1.4f, 1.4f)
            val invLength = 1f / kotlin.math.sqrt(nx * nx + ny * ny + 1f)
            val i = (y * columns + x) * 3
            normals[i] = nx * invLength
            normals[i + 1] = ny * invLength
            normals[i + 2] = invLength
        }
        return normals
    }

    /** Same reflection coefficients and coverage order as CREDENTIAL_OPTICAL_AGSL. */
    fun reflectionAlpha(diffuse: Float, specular: Float, fresnel: Float, gain: Float, coverage: Float): Float =
        ((diffuse * 0.035f + specular * 0.18f + fresnel * 0.22f) * gain)
            .coerceIn(0f, 0.30f) * coverage.coerceIn(0f, 1f)

    /** Size of one relief cell in canvas pixels, independent of bitmap resolution. */
    fun sampleStep(extent: Float, cells: Int): Float =
        (if (extent.isFinite()) extent.coerceAtLeast(1f) else 1f) / cells.coerceAtLeast(1)
}
