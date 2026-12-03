// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.hardware.SensorManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreviewDisplayRotationInstrumentedTest {
    private val identity = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    private fun remap(rotation: PreviewDisplayRotation, source: FloatArray = identity): FloatArray {
        val result = FloatArray(9)
        assertTrue(SensorManager.remapCoordinateSystem(
            source, rotation.x.androidSensorAxis(), rotation.y.androidSensorAxis(), result
        ))
        return result
    }

    @Test fun naturalAxesPreserveIdentity() {
        assertArrayEquals(identity, remap(PreviewDisplayRotation.NATURAL), 0.00001f)
    }

    @Test fun quarterTurnUsesScreenAxes() {
        assertArrayEquals(floatArrayOf(0f, 1f, 0f, -1f, 0f, 0f, 0f, 0f, 1f),
            remap(PreviewDisplayRotation.QUARTER), 0.00001f)
    }

    @Test fun halfTurnUsesScreenAxes() {
        assertArrayEquals(floatArrayOf(-1f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 1f),
            remap(PreviewDisplayRotation.HALF), 0.00001f)
    }

    @Test fun threeQuarterTurnUsesScreenAxes() {
        assertArrayEquals(floatArrayOf(0f, -1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f),
            remap(PreviewDisplayRotation.THREE_QUARTERS), 0.00001f)
    }

    @Test fun flatDeviceRemainsFlatInEveryScreenOrientation() {
        for (rotation in PreviewDisplayRotation.entries) {
            val angles = SensorManager.getOrientation(remap(rotation), FloatArray(3))
            assertEquals(0f, angles[1], 0.00001f)
            assertEquals(0f, angles[2], 0.00001f)
        }
    }

    @Test fun remappingDoesNotModifyOriginalMatrix() {
        val original = identity.copyOf()
        remap(PreviewDisplayRotation.QUARTER, original)
        assertArrayEquals(identity, original, 0.00001f)
    }

    @Test fun quarterTurnAndInverseRestoreTiltedMatrix() {
        val c = kotlin.math.cos(0.3f)
        val s = kotlin.math.sin(0.3f)
        val tilted = floatArrayOf(1f, 0f, 0f, 0f, c, -s, 0f, s, c)
        val restored = remap(PreviewDisplayRotation.THREE_QUARTERS,
            remap(PreviewDisplayRotation.QUARTER, tilted))
        assertArrayEquals(tilted, restored, 0.00001f)
    }
    @Test fun nearVerticalQuaternionStaysFiniteInEveryDisplayRotation() {
        val raw = floatArrayOf(0.72f, 0f, 0f, 0.72f, Float.NaN)
        val normalised = FloatArray(4)
        assertTrue(normalizePreviewRotationVector(raw, normalised))
        val full = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(full, normalised)
        for (rotation in PreviewDisplayRotation.entries) {
            val adjusted = remap(rotation, full)
            assertTrue(clampPreviewPitchSine(adjusted))
            val angles = SensorManager.getOrientation(adjusted, FloatArray(3))
            assertTrue(angles.all { it.isFinite() })
        }
        assertEquals(0.72f, raw[0], 0f)
        assertEquals(0.72f, raw[3], 0f)
        // The fifth component is accuracy metadata, not part of the quaternion.
        assertTrue(raw[4].isNaN())
    }

    @Test fun nearVerticalPitchMatchesNormalisedReferenceInNaturalOrientation() {
        val vector = FloatArray(4)
        assertTrue(normalizePreviewRotationVector(floatArrayOf(0.72f, 0f, 0f, 0.72f), vector))
        val matrix = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(matrix, vector)
        val adjusted = remap(PreviewDisplayRotation.NATURAL, matrix)
        assertTrue(clampPreviewPitchSine(adjusted))
        val angles = SensorManager.getOrientation(adjusted, FloatArray(3))
        assertEquals(-(Math.PI / 2).toFloat(), angles[1], 0.001f)
    }
}
