// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfPageCoordinateMapperTest {
    private fun rect() = PdfPageRect(left = 10f, bottom = 20f, right = 210f, top = 320f)

    @Test
    fun mapsCropBoxCornersWithoutAssumingZeroOrigin() {
        val mapper = PdfPageCoordinateMapper(rect(), 0)
        assertEquals(PdfPagePoint(0f, 1f), mapper.map(PdfPagePoint(10f, 20f)))
        assertEquals(PdfPagePoint(1f, 0f), mapper.map(PdfPagePoint(210f, 320f)))
        assertEquals(200f, mapper.displayWidthPoints)
        assertEquals(300f, mapper.displayHeightPoints)
    }

    @Test
    fun appliesNinetyDegreeRotationBeforeNormalization() {
        val mapper = PdfPageCoordinateMapper(rect(), 90)
        assertEquals(300f, mapper.displayWidthPoints)
        assertEquals(200f, mapper.displayHeightPoints)
        assertEquals(PdfPagePoint(0f, 0f), mapper.map(PdfPagePoint(10f, 320f)))
        assertEquals(PdfPagePoint(1f, 1f), mapper.map(PdfPagePoint(210f, 20f)))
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
        assertEquals(DocumentBounds(0.2f, 0.46666667f, 0.7f, 0.8f), bounds)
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
        assertEquals(PdfNormalizedPoint(0.2f, 0.8f), quad?.p00)
        assertEquals(PdfNormalizedPoint(0.7f, 0.73333335f), quad?.p10)
        assertEquals(PdfNormalizedPoint(0.25f, 0.46666667f), quad?.p01)
        assertEquals(PdfNormalizedPoint(0.75f, 0.4f), quad?.p11)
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
        assertEquals(PdfNormalizedPoint(-0.1f, 1.0333333f), quad?.p00)
        assertEquals(DocumentBounds(0f, 0.93333334f, 0.1f, 1f), mapper.bounds(corners))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonOrthogonalPageRotation() {
        PdfPageCoordinateMapper(rect(), 45)
    }
}
