// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.google.zxing.qrcode.QRCodeReader
import java.nio.ByteBuffer
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService

/** Four independent ZXing instances; no shared mutable decoder state. */
internal object QrMultiDecoder {
    internal data class Area(val x: Int, val y: Int, val width: Int, val height: Int)
    private fun areas(w: Int, h: Int): List<Area> {
        val x0 = w / 2; val y0 = h / 2
        val overlapX = w / 8; val overlapY = h / 8
        val right = minOf(w, x0 + overlapX); val bottom = minOf(h, y0 + overlapY)
        val left = maxOf(0, x0 - overlapX); val top = maxOf(0, y0 - overlapY)
        return listOf(Area(0, 0, right, bottom), Area(left, 0, w - left, bottom),
            Area(0, top, right, h - top), Area(left, top, w - left, h - top))
    }
    private fun strips(w: Int, h: Int): List<Area> {
        val x = w / 2; val y = h / 2
        val ox = w / 8; val oy = h / 8
        return listOf(Area(0, 0, x + ox, h), Area(x - ox, 0, w - x + ox, h),
            Area(0, 0, w, y + oy), Area(0, y - oy, w, h - y + oy))
    }
    fun luminance(buffer: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int): ByteArray {
        require(width > 0 && height > 0 && width.toLong() * height <= 16_000_000L)
        require(pixelStride > 0 && rowStride.toLong() >= (width - 1L) * pixelStride + 1)
        val source = buffer.duplicate()
        val base = source.position()
        require(base.toLong() + (height - 1L) * rowStride + (width - 1L) * pixelStride < source.limit())
        val result = ByteArray(width * height)
        for (y in 0 until height) {
            val row = base + y * rowStride
            if (pixelStride == 1) {
                source.position(row)
                source.get(result, y * width, width)
            } else for (x in 0 until width) result[y * width + x] = source.get(row + x * pixelStride)
        }
        return result
    }
    private fun bitmap(y: ByteArray, w: Int, h: Int, area: Area) =
        BinaryBitmap(HybridBinarizer(PlanarYUVLuminanceSource(y, w, h,
            area.x, area.y, area.width, area.height, false)))

    fun decode(y: ByteArray, width: Int, height: Int, workers: ExecutorService, fullSearch: Boolean): List<String> {
        require(width >= 2 && height >= 2 && width.toLong() * height == y.size.toLong())
        fun scan(regions: List<Area>): List<String> {
            val jobs = regions.map { area ->
                Callable {
                    try { QRCodeReader().decode(bitmap(y, width, height, area), mapOf(DecodeHintType.TRY_HARDER to true)).text }
                    catch (_: ReaderException) { null }
                }
            }
            return workers.invokeAll(jobs).mapNotNull { it.get() }
                .filter { it.startsWith(QrFileProtocol.PREFIX + ".") }
        }
        val found = scan(areas(width, height)).toMutableSet()
        // Exact halves avoid introducing partial finder patterns from the neighbouring symbol.
        if (found.size < 2) {
            val x = width / 2; val mid = height / 2
            found.addAll(scan(listOf(Area(0, 0, x, height), Area(x, 0, width - x, height),
                Area(0, 0, width, mid), Area(0, mid, width, height - mid))))
        }
        // Two larger QR symbols can straddle the quadrant boundaries.
        // Overlapping horizontal/vertical half-frames cover either phone orientation.
        if (found.size < 2 || (fullSearch && found.size < 4)) {
            found.addAll(scan(strips(width, height)))
        }
        // A sender may be off-centre, rotated, or using a single large QR.
        // Fall back periodically to full-image multi-detection, including codes crossing crop borders.
        if (found.size < 2 || (fullSearch && found.size < 4)) {
            val whole = bitmap(y, width, height, Area(0, 0, width, height))
            try {
                QRCodeMultiReader().decodeMultiple(whole, mapOf(DecodeHintType.TRY_HARDER to true))
                    .forEach { found.add(it.text) }
            } catch (_: ReaderException) {
                if (found.isEmpty()) try { found.add(QRCodeReader().decode(whole).text) }
                catch (_: ReaderException) { }
            }
        }
        return found.filter { it.startsWith(QrFileProtocol.PREFIX + ".") }
    }
}
