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
}
