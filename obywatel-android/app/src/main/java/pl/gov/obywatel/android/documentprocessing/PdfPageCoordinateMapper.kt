// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

internal data class PdfPageRect(val left: Float, val bottom: Float, val right: Float, val top: Float) {
    init { require(right > left && top > bottom) { "Obszar strony PDF musi mieć dodatnie wymiary." } }
    val width: Float get() = right - left
    val height: Float get() = top - bottom
}

internal data class PdfPagePoint(val x: Float, val y: Float)

internal class PdfPageCoordinateMapper(
    private val cropBox: PdfPageRect,
    rotationDegrees: Int
) {
    private val rotation = ((rotationDegrees % 360) + 360) % 360
    init { require(rotation % 90 == 0) { "Obrót strony PDF musi być wielokrotnością 90 stopni." } }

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
        return PdfPagePoint(displayX / displayWidthPoints, 1f - displayY / displayHeightPoints)
    }

    fun quadrilateral(corners: List<PdfPagePoint>): DocumentQuadrilateral? {
        if (corners.size != 4) return null
        val p = corners.map(::map)
        return DocumentQuadrilateral(
            PdfNormalizedPoint(p[0].x, p[0].y), PdfNormalizedPoint(p[1].x, p[1].y),
            PdfNormalizedPoint(p[2].x, p[2].y), PdfNormalizedPoint(p[3].x, p[3].y)
        )
    }

    fun bounds(corners: List<PdfPagePoint>): DocumentBounds? {
        val q = quadrilateral(corners) ?: return null
        val p = listOf(q.p00, q.p10, q.p01, q.p11)
        val left = p.minOf { it.x }.coerceIn(0f, 1f)
        val top = p.minOf { it.y }.coerceIn(0f, 1f)
        val right = p.maxOf { it.x }.coerceIn(0f, 1f)
        val bottom = p.maxOf { it.y }.coerceIn(0f, 1f)
        if (right <= left || bottom <= top) return null
        return DocumentBounds(left, top, right, bottom)
    }
}