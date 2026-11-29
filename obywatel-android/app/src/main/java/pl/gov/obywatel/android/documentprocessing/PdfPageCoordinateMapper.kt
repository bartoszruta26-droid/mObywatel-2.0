// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

/** PDF user-space rectangle. Coordinates use the PDF bottom-left origin. */
internal data class PdfPageRect(
    val left: Float,
    val bottom: Float,
    val right: Float,
    val top: Float
) {
    init {
        require(right > left && top > bottom) { "Obszar strony PDF musi mieć dodatnie wymiary." }
    }

    val width: Float get() = right - left
    val height: Float get() = top - bottom
}

/** A point in PDF user space (origin at the lower-left of the unrotated page). */
internal data class PdfPagePoint(val x: Float, val y: Float)

/**
 * Maps PDF user-space coordinates into normalized display coordinates (top-left origin).
 *
 * The mapper uses the effective CropBox, including non-zero lower-left offsets, and
 * applies the page /Rotate value before normalization. It intentionally accepts
 * arbitrary points so callers can first apply the complete image/text CTM and then
 * map all four transformed corners instead of reducing a rotated object prematurely
 * to an axis-aligned rectangle in PDF user space.
 */
internal class PdfPageCoordinateMapper(
    private val cropBox: PdfPageRect,
    rotationDegrees: Int
) {
    private val rotation = ((rotationDegrees % 360) + 360) % 360

    init {
        require(rotation % 90 == 0) { "Obrót strony PDF musi być wielokrotnością 90 stopni." }
    }

    val displayWidthPoints: Float
        get() = if (rotation == 90 || rotation == 270) cropBox.height else cropBox.width

    val displayHeightPoints: Float
        get() = if (rotation == 90 || rotation == 270) cropBox.width else cropBox.height

    fun map(point: PdfPagePoint): PdfPagePoint {
        val x = point.x - cropBox.left
        val y = point.y - cropBox.bottom
        val (displayX, displayY) = when (rotation) {
            0 -> x to y
            90 -> y to cropBox.width - x
            180 -> cropBox.width - x to cropBox.height - y
            270 -> cropBox.height - y to x
            else -> error("Nieobsługiwany obrót strony.")
        }
        return PdfPagePoint(
            x = (displayX / displayWidthPoints).coerceIn(0f, 1f),
            y = (1f - displayY / displayHeightPoints).coerceIn(0f, 1f)
        )
    }

    fun quadrilateral(corners: List<PdfPagePoint>): DocumentQuadrilateral? {
        if (corners.size != 4) return null
        val mapped = corners.map(::map)
        return DocumentQuadrilateral(
            topLeft = PdfNormalizedPoint(mapped[0].x, mapped[0].y),
            topRight = PdfNormalizedPoint(mapped[1].x, mapped[1].y),
            bottomRight = PdfNormalizedPoint(mapped[3].x, mapped[3].y),
            bottomLeft = PdfNormalizedPoint(mapped[2].x, mapped[2].y)
        )
    }

    fun bounds(corners: List<PdfPagePoint>): DocumentBounds? {
        val quad = quadrilateral(corners) ?: return null
        val points = listOf(quad.topLeft, quad.topRight, quad.bottomRight, quad.bottomLeft)
        val left = points.minOf { it.x }
        val top = points.minOf { it.y }
        val right = points.maxOf { it.x }
        val bottom = points.maxOf { it.y }
        if (right <= left || bottom <= top) return null
        return DocumentBounds(left, top, right, bottom)
    }
}
