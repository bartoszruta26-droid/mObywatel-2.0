// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewRotationVectorTest {
    @Test fun identityThree() {
        assertEquals(true, isUsablePreviewRotationVector(floatArrayOf(0f,0f,0f)))
    }

    @Test fun identityFour() {
        assertEquals(true, isUsablePreviewRotationVector(floatArrayOf(0f,0f,0f,1f)))
    }

    @Test fun negativeScalar() {
        assertEquals(true, isUsablePreviewRotationVector(floatArrayOf(0f,0f,0f,-1f)))
    }

    @Test fun halfTurn() {
        assertEquals(true, isUsablePreviewRotationVector(floatArrayOf(1f,0f,0f,0f)))
    }

    @Test fun roundoffTolerated() {
        assertEquals(true, isUsablePreviewRotationVector(floatArrayOf(1.001f,0f,0f)))
    }

    @Test fun unknownAccuracyIgnored() {
        assertEquals(true, isUsablePreviewRotationVector(floatArrayOf(0f,0f,0f,1f,Float.NaN)))
    }

    @Test fun empty() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf()))
    }

    @Test fun short() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(0f,0f)))
    }

    @Test fun nonfiniteX() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(Float.NaN,0f,0f)))
    }

    @Test fun nonfiniteY() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(0f,Float.POSITIVE_INFINITY,0f)))
    }

    @Test fun nonfiniteZ() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(0f,0f,Float.NEGATIVE_INFINITY)))
    }

    @Test fun nonfiniteW() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(0f,0f,0f,Float.NaN)))
    }

    @Test fun infiniteW() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(0f,0f,0f,Float.POSITIVE_INFINITY)))
    }

    @Test fun oversizedImplicitVector() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(1f,1f,0f)))
    }

    @Test fun zeroExplicitQuaternion() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(0f,0f,0f,0f)))
    }

    @Test fun oversizedExplicitQuaternion() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(1f,0f,0f,1f)))
    }

    @Test fun hugeFiniteComponents() {
        assertEquals(false, isUsablePreviewRotationVector(floatArrayOf(Float.MAX_VALUE,0f,0f)))
    }

    @Test fun normalizedVector() {
        assertEquals(true, isUsablePreviewRotationVector(floatArrayOf(0.5f,0.5f,0.5f,0.5f)))
    }

    @Test fun acceptedDriftCannotProduceANonFinitePitch() {
        val output = FloatArray(4)
        val raw = floatArrayOf(0.72f, 0f, 0f, 0.72f)
        check(normalizePreviewRotationVector(raw, output))
        check(kotlin.math.abs(output.sumOf { it.toDouble() * it } - 1.0) < 1e-6)
        // Android's 3x3 rotation matrix contains 2*x*w for this sample.
        val pitchTerm = 2f * output[0] * output[3]
        check(kotlin.math.asin(pitchTerm).isFinite())
    }

    @Test fun implicitScalarIsReconstructedAndNearHalfTurnIsNormalized() {
        val output = FloatArray(4)
        check(normalizePreviewRotationVector(floatArrayOf(0f, 0.6f, 0f), output))
        check(kotlin.math.abs(output[3] - 0.8f) < 1e-6)
        check(normalizePreviewRotationVector(floatArrayOf(1.001f, 0f, 0f), output))
        check(output.contentEquals(floatArrayOf(1f, 0f, 0f, 0f)))
    }

    @Test fun negativeScalarAndSourceArePreservedWithoutReadingAccuracy() {
        val input = floatArrayOf(0.5f, 0.5f, 0.5f, -0.5f, Float.NaN)
        val snapshot = input.copyOf()
        val out = FloatArray(4)
        check(normalizePreviewRotationVector(input, out))
        check(out.contentEquals(floatArrayOf(0.5f, 0.5f, 0.5f, -0.5f)))
        check(input.contentEquals(snapshot))
    }

    @Test fun rejectedInputDoesNotChangeDestination() {
        val out = floatArrayOf(3f, 4f, 5f, 6f)
        for (invalid in listOf(floatArrayOf(0f, 0f), floatArrayOf(0f, 0f, 0f, 0f),
            floatArrayOf(Float.NaN, 0f, 0f, 1f), floatArrayOf(1f, 0f, 0f, 1f))) {
            check(!normalizePreviewRotationVector(invalid, out))
            check(out.contentEquals(floatArrayOf(3f, 4f, 5f, 6f)))
        }
    }


    @Test fun remappedPitchSineClampsBothRoundingEdges() {
        for (sign in listOf(-1f, 1f)) {
            val matrix = FloatArray(9)
            matrix[7] = sign * 1.0000001f
            matrix[6] = 0.125f
            check(clampPreviewPitchSine(matrix))
            check(matrix[7] == sign)
            check(matrix[6] == 0.125f)
            check(kotlin.math.asin(-matrix[7]).isFinite())
        }
    }

    @Test fun aMateriallyInvalidPitchSineIsRejected() {
        for (invalid in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1.02f)) {
            val matrix = FloatArray(9)
            matrix[7] = invalid
            val copy = matrix.copyOf()
            check(!clampPreviewPitchSine(matrix))
            check(matrix.contentEquals(copy))
        }
        check(!clampPreviewPitchSine(FloatArray(8)))
    }

}
