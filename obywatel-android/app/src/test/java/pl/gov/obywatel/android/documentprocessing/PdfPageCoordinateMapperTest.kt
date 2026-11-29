// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PdfPageCoordinateMapperTest {
    private fun rect() = PdfPageRect(10f, 20f, 210f, 320f)
    private fun assertPoint(x: Float, y: Float, p: PdfPagePoint) {
        assertEquals(x, p.x, 0.00001f); assertEquals(y, p.y, 0.00001f)
    }
    private fun assertBounds(expected: DocumentBounds, actual: DocumentBounds?) {
        assertNotNull(actual)
        assertEquals(expected.left, actual!!.left, 0.00001f)
        assertEquals(expected.top, actual.top, 0.00001f)
        assertEquals(expected.right, actual.right, 0.00001f)
        assertEquals(expected.bottom, actual.bottom, 0.00001f)
    }

    @Test fun mapsCropBoxCornersWithoutAssumingZeroOrigin() {
        val m = PdfPageCoordinateMapper(rect(), 0)
        assertPoint(0f, 1f, m.map(PdfPagePoint(10f, 20f)))
        assertPoint(1f, 0f, m.map(PdfPagePoint(210f, 320f)))
        assertEquals(200f, m.displayWidthPoints); assertEquals(300f, m.displayHeightPoints)
    }
    @Test fun appliesNinetyDegreeRotationBeforeNormalization() {
        val m = PdfPageCoordinateMapper(rect(), 90)
        assertEquals(300f, m.displayWidthPoints); assertEquals(200f, m.displayHeightPoints)
        assertPoint(1f, 0f, m.map(PdfPagePoint(10f, 320f)))
        assertPoint(0f, 1f, m.map(PdfPagePoint(210f, 20f)))
    }
    @Test fun normalizesNegativeAndFullTurnRotations() {
        val negative = PdfPageCoordinateMapper(rect(), -90)
        val fullTurn = PdfPageCoordinateMapper(rect(), 360)
        assertEquals(PdfPageCoordinateMapper(rect(), 270).map(PdfPagePoint(50f, 100f)), negative.map(PdfPagePoint(50f, 100f)))
        assertEquals(PdfPageCoordinateMapper(rect(), 0).map(PdfPagePoint(50f, 100f)), fullTurn.map(PdfPagePoint(50f, 100f)))
    }
    @Test fun mapsAllFourTransformedImageCornersBeforeBuildingBounds() {
        val m = PdfPageCoordinateMapper(rect(), 0)
        val bounds = m.bounds(listOf(PdfPagePoint(50f,80f),PdfPagePoint(150f,80f),PdfPagePoint(50f,180f),PdfPagePoint(150f,180f)))
        assertBounds(DocumentBounds(0.2f, 0.46666667f, 0.7f, 0.8f), bounds)
    }
    @Test fun preservesFourDistinctCornersForSkewedImagePlacement() {
        val q = PdfPageCoordinateMapper(rect(), 0).quadrilateral(listOf(
            PdfPagePoint(50f,80f),PdfPagePoint(150f,100f),PdfPagePoint(60f,180f),PdfPagePoint(160f,200f)
        ))
        assertNotNull(q)
        assertEquals(0.2f,q!!.p00.x,0.00001f); assertEquals(0.8f,q.p00.y,0.00001f)
        assertEquals(0.7f,q.p10.x,0.00001f); assertEquals(0.73333335f,q.p10.y,0.00001f)
        assertEquals(0.25f,q.p01.x,0.00001f); assertEquals(0.46666667f,q.p01.y,0.00001f)
        assertEquals(0.75f,q.p11.x,0.00001f); assertEquals(0.4f,q.p11.y,0.00001f)
    }
    @Test fun keepsImageCornersOutsideCropBoxWhileClippingLegacyBounds() {
        val m = PdfPageCoordinateMapper(rect(), 0)
        val corners = listOf(PdfPagePoint(-10f,10f),PdfPagePoint(30f,10f),PdfPagePoint(-10f,40f),PdfPagePoint(30f,40f))
        val q = m.quadrilateral(corners)
        assertNotNull(q); assertEquals(-0.1f,q!!.p00.x,0.00001f); assertEquals(1.0333333f,q.p00.y,0.00001f)
        assertBounds(DocumentBounds(0f,0.93333334f,0.1f,1f),m.bounds(corners))
    }
    @Test fun appliesOneHundredEightyDegreeRotationBeforeNormalization() {
        val m = PdfPageCoordinateMapper(rect(), 180)
        assertPoint(1f, 0f, m.map(PdfPagePoint(10f, 20f)))
        assertPoint(0f, 1f, m.map(PdfPagePoint(210f, 320f)))
        assertEquals(200f, m.displayWidthPoints)
        assertEquals(300f, m.displayHeightPoints)
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsNonOrthogonalPageRotation() {
        PdfPageCoordinateMapper(rect(),45)
    }
}