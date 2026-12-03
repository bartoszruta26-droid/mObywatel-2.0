// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialReliefMapTest {
    @Test
    fun quantizationUsesRequestedGrayscaleDepth() {
        assertEquals(1f / 15f, CredentialReliefMap.quantizeLuminance(0.07f, 4), 0.0001f)
        assertEquals(1f / 63f, CredentialReliefMap.quantizeLuminance(0.01f, 6), 0.0001f)
        assertEquals(1f / 255f, CredentialReliefMap.quantizeLuminance(0.002f, 8), 0.0001f)
    }

    @Test
    fun gaussianSmoothingSoftensEdgesAndPreservesConstantFields() {
        val constant = FloatArray(9) { 0.4f }
        assertTrue(CredentialReliefMap.gaussianSmooth(constant, 3, 3).all { kotlin.math.abs(it - 0.4f) < 0.0001f })
        val edge = floatArrayOf(0f, 0f, 0f, 0f, 1f, 1f, 0f, 1f, 1f)
        val smooth = CredentialReliefMap.gaussianSmooth(edge, 3, 3)
        assertTrue(smooth[4] < edge[4])
        assertTrue(smooth[0] > edge[0])
    }

    @Test
    fun separableGaussianMatchesOriginalKernelIncludingClampedEdges() {
        for ((columns, rows) in listOf(1 to 1, 1 to 7, 9 to 1, 2 to 2, 5 to 8, 48 to 72)) {
            val values = FloatArray(columns * rows) { ((it * 37 + 13) % 256) / 255f }
            val weights = intArrayOf(1, 2, 1)
            val actual = CredentialReliefMap.gaussianSmooth(values, columns, rows)
            for (y in 0 until rows) for (x in 0 until columns) {
                var expected = 0f
                for (dy in -1..1) for (dx in -1..1) {
                    val sx = (x + dx).coerceIn(0, columns - 1)
                    val sy = (y + dy).coerceIn(0, rows - 1)
                    expected += values[sy * columns + sx] * weights[dx + 1] * weights[dy + 1]
                }
                assertEquals("Cell ($x, $y) of ${columns}x${rows}", expected / 16f,
                    actual[y * columns + x], 0.000001f)
            }
        }
    }

    @Test
    fun unitNormalsPreserveFlatSurfacesAndZeroStrength() {
        for (gain in listOf(0f, 1f, 2.5f)) {
            val normals = CredentialReliefMap.unitNormals(FloatArray(12) { 0.4f }, 4, 3, gain)
            assertEquals(36, normals.size)
            for (i in 0 until 12) {
                assertEquals(0f, normals[i * 3], 0.000001f)
                assertEquals(0f, normals[i * 3 + 1], 0.000001f)
                assertEquals(1f, normals[i * 3 + 2], 0.000001f)
            }
        }
        val varying = FloatArray(12) { it / 11f }
        assertTrue(CredentialReliefMap.unitNormals(varying, 4, 3, 0f)
            .contentEquals(FloatArray(36) { if (it % 3 == 2) 1f else 0f }))
    }

    @Test
    fun unitNormalsPreserveSobelDirectionAndUnitLength() {
        val heights = FloatArray(15) { (it % 5) / 4f }
        val normals = CredentialReliefMap.unitNormals(heights, 5, 3, 1f)
        for (i in 0 until 15) {
            val nx = normals[i * 3]
            val ny = normals[i * 3 + 1]
            val nz = normals[i * 3 + 2]
            assertTrue(nx < 0f)
            assertEquals(0f, ny, 0.000001f)
            assertTrue(nz > 0f)
            assertEquals(1f, nx * nx + ny * ny + nz * nz, 0.000001f)
        }
        val center = (1 * 5 + 2) * 3
        val slope = -1.4f
        val length = kotlin.math.sqrt(slope * slope + 1f)
        assertEquals(slope / length, normals[center], 0.000001f)
        assertEquals(1f / length, normals[center + 2], 0.000001f)
    }

    @Test
    fun opticalReflectionUsesCoverageIndependentlyOfSpecularGloss() {
        assertEquals(0.035f, CredentialReliefMap.reflectionAlpha(1f, 0f, 0f, 1f, 1f), 0.000001f)
        assertEquals(0f, CredentialReliefMap.reflectionAlpha(1f, 0f, 0f, 1f, 0f), 0.000001f)
        assertEquals(0.15f, CredentialReliefMap.reflectionAlpha(1f, 1f, 1f, 1.55f, 0.5f), 0.000001f)
        assertEquals(0.09f, CredentialReliefMap.reflectionAlpha(0f, 0.5f, 0f, 1f, 1f), 0.000001f)
    }

    @Test
    fun reliefStepIsDefinedByCanvasAndGridRatherThanSourceTextureSize() {
        assertEquals(6f, CredentialReliefMap.sampleStep(288f, 48), 0.000001f)
        assertEquals(6f, CredentialReliefMap.sampleStep(432f, 72), 0.000001f)
        assertEquals(3f, CredentialReliefMap.sampleStep(288f, 96), 0.000001f)
        assertEquals(1f, CredentialReliefMap.sampleStep(0f, 0), 0.000001f)
        assertEquals(0.125f, CredentialReliefMap.sampleStep(Float.NaN, 8), 0.000001f)
    }
}
