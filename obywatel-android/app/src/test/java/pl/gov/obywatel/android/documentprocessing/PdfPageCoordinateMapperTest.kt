// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PdfPageCoordinateMapperTest {
    private fun rect() = PdfPageRect(left = 10f, bottom = 20f, right = 210f, top = 320f)

    private fun assertPoint(expectedX: Float, expectedY: Float, actual: PdfPagePoint) {
        assertEquals(expectedX, actual.x, 0.00001f)
        assertEquals(expectedY, actual.y, 0.00001f)
    }

    private fun assertBounds(
        expected: DocumentBounds,
        actual: DocumentBounds?
    ) {
        assertNotNull(actual)
        assertEquals(expected.left, actual!!.left, 0.00001f)
        assertEquals(expected.top, actual.top, 0.00001f)
        assertEquals(expected.right, actual.right, 0.00001f)
        assertEquals(expected.bottom, actual.bottom, 0.00001f)
    }

    @Test
    fun mapsCropBoxCornersWithoutAssumingZeroOrigin() {
        val mapper = PdfPageCoordinateMapper(rect(), 0)
        assertPoint(0f, 1f, mapper.map(PdfPagePoint(10f, 20f)))
        assertPoint(1f, 0f, mapper.map(PdfPagePoint(210f, 320f)))
        assertEquals(200f, mapper.displayWidthPoints)
        assertEquals(300f, mapper.displayHeightPoints)
    }

    @Test
    fun appliesNinetyDegreeRotationBeforeNormalization() {
        val mapper = PdfPageCoordinateMapper(rect(), 90)
        assertEquals(300f, mapper.displayWidthPoints)
        assertEquals(200f, mapper.displayHeightPoints)
        // A 90-degree clockwise page rotation moves the unrotated upper-left
        // CropBox corner to the displayed upper-right corner.
        assertPoint(1f, 0f, mapper.map(PdfPagePoint(10f, 320f)))
        assertPoint(0f, 1f, mapper.map(PdfPagePoint(210f, 20f)))
    }

    @Test
    fun normalizesNegativeAndFullTurnRotations() {
        val negative = PdfPageCoordinateMapper(rect(), -90)
        val fullTurn = PdfPageCoordinateMapper(rect(), 360)
        assertEquals(
            PdfPageCoordinateMapper(rect(), 270).map(PdfPagePoint(50f, 100f)),
            negative.map(PdfPagePoint(50f, 100f))
        )
        assertEquals(
            PdfPageCoordinateMapper(rect(), 0).map(PdfPagePoint(50f, 100f)),
            fullTurn.map(PdfPagePoint(50f, 100f))
        )
    }

    @Test
    fun mapsAllFourTransformedImageCornersBeforeBuildingBounds() {
        val mapper = PdfPageCoordinateMapper(rect(), 0)
        val bounds = mapper.bounds(
            listOf(
                PdfPagePoint(50f, 80f),
                PdfPagePoint(150f, 80f),
                PdfPagePoint(50f, 180f),
                PdfPagePoint(150f, 180f)
            )
        )
        assertBounds(DocumentBounds(0.2f, 0.46666667f, 0.7f, 0.8f), bounds)
    }

    @Test
    fun preservesFourDistinctCornersForSkewedImagePlacement() {
        val mapper = PdfPageCoordinateMapper(rect(), 0)
        val quad = mapper.quadrilateral(
            listOf(
                PdfPagePoint(50f, 80f),
                PdfPagePoint(150f, 100f),
                PdfPagePoint(60f, 180f),
                PdfPagePoint(160f, 200f)
            )
        )
        assertNotNull(quad)
        assertEquals(0.2f, quad!!.p00.x, 0.00001f)
        assertEquals(0.8f, quad.p00.y, 0.00001f)
        assertEquals(0.7f, quad.p10.x, 0.00001f)
        assertEquals(0.73333335f, quad.p10.y, 0.00001f)
        assertEquals(0.25f, quad.p01.x, 0.00001f)
        assertEquals(0.46666667f, quad.p01.y, 0.00001f)
        assertEquals(0.75f, quad.p11.x, 0.00001f)
        assertEquals(0.4f, quad.p11.y, 0.00001f)
    }

    @Test
    fun keepsImageCornersOutsideCropBoxWhileClippingLegacyBounds() {
        val mapper = PdfPageCoordinateMapper(rect(), 0)
        val corners = listOf(
            PdfPagePoint(-10f, 10f),
            PdfPagePoint(30f, 10f),
            PdfPagePoint(-10f, 40f),
            PdfPagePoint(30f, 40f)
        )
        val quad = mapper.quadrilateral(corners)
        assertNotNull(quad)
        assertEquals(-0.1f, quad!!.p00.x, 0.00001f)
        assertEquals(1.0333333f, quad.p00.y, 0.00001f)
        assertBounds(DocumentBounds(0f, 0.93333334f, 0.1f, 1f), mapper.bounds(corners))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonOrthogonalPageRotation() {
        PdfPageCoordinateMapper(rect(), 45)
    }
}
