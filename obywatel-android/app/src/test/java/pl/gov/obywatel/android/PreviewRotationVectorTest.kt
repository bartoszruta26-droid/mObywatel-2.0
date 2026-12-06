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
}
