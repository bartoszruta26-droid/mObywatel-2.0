// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.util.concurrent.Executors

class QrMultiTransferTest {
    @Test fun quarterPhasesCoverEverySizeWithoutDuplicates() {
        for (n in 1..104) {
            val order = (0 until n).toList()
            val ticks = QrMultiSchedule.idealTicks(n, 4)
            val all = (0 until ticks).flatMap { tick ->
                val row = QrMultiSchedule.positions(order, tick, 4, true)
                assertEquals(minOf(4, n), row.distinct().size)
                row
            }
            assertEquals(order.toSet(), all.toSet())
        }
        assertEquals(listOf(0, 25, 50, 75), QrMultiSchedule.positions((0..99).toList(), 0, 4, true))
        assertEquals(listOf(25, 50, 75, 0), QrMultiSchedule.positions((0..99).toList(), 100, 4, true))
    }

    @Test fun rotationMovesSymbolsBetweenPhysicalQuadrants() {
        val order = (0..15).toList()
        val seen = (0 until 4).map { cycle ->
            QrMultiSchedule.positions(order, cycle * order.size, 4, true).indexOf(0)
        }
        assertEquals(setOf(0, 1, 2, 3), seen.toSet())
    }

    @Test fun interleavingAndRepairSelectionPreserveAllFrameIdentities() {
        for (n in listOf(1, 2, 3, 12, 13, 14, 25, 36, 87)) {
            val data = ByteArray(n * 700) { (65 + it % 26).toByte() }
            val tx = QrFileProtocol.encode("sample.txt", "text/plain", data, QrFileProtocol.Profile.ROBUST)
            val order = QrMultiSchedule.order(tx.meta)
            assertEquals(tx.indices.toSet(), order.toSet())
            assertEquals(tx.size, order.size)
            val subset = tx.indices.filter { it % 3 == 0 }
            assertEquals(subset.toSet(), QrMultiSchedule.order(tx.meta, subset).toSet())
            val r = QrFileProtocol.Receiver()
            var result: QrFileProtocol.Received? = null
            // Lose two symbols per FEC group while maintaining both parity symbols.
            order.forEach { index ->
                val raw = tx[index]
                val f = QrFileProtocol.decode(raw)
                val groupSize = minOf(QrFileProtocol.GROUP, tx.meta.count - f.index / QrFileProtocol.GROUP * QrFileProtocol.GROUP)
                if (result == null && (tx.meta.count == 1 || f.kind != 0 ||
                    f.index % QrFileProtocol.GROUP >= minOf(2, groupSize))) result = r.accept(raw)
            }
            assertArrayEquals(data, requireNotNull(result).bytes)
        }
    }

    @Test fun fourRealQrSymbolsDecodeFromOneSyntheticCameraImage() {
        val tx = QrFileProtocol.encode("sample.txt", "text/plain",
            ByteArray(3000) { (65 + it % 26).toByte() }, QrFileProtocol.Profile.ROBUST)
        val selected = QrMultiSchedule.positions(QrMultiSchedule.order(tx.meta), 0, 4, true)
        val codes = selected.map { tx[it] }
        val tile = 480
        val w = tile * 2
        val y = ByteArray(w * w) { 0xff.toByte() }
        codes.forEachIndexed { slot, raw ->
            val qr = QRCodeWriter().encode(raw, BarcodeFormat.QR_CODE, tile, tile,
                mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.Q, EncodeHintType.MARGIN to 4))
            for (row in 0 until tile) for (col in 0 until tile) {
                if (qr[col, row]) y[(slot / 2 * tile + row) * w + slot % 2 * tile + col] = 0
            }
        }
        val workers = Executors.newFixedThreadPool(4)
        try {
            assertEquals(codes.toSet(), QrMultiDecoder.decode(y, w, w, workers, true).toSet())
        } finally { workers.shutdownNow() }
    }

    @Test fun twoHalfPhasesCoverAllSizesAndRotatePositions() {
        for (n in 1..104) {
            val order = (0 until n).toList()
            val all = (0 until QrMultiSchedule.idealTicks(n, 2)).flatMap { tick ->
                val row = QrMultiSchedule.positions(order, tick, 2, true)
                assertEquals(minOf(2, n), row.distinct().size)
                row
            }
            assertEquals(order.toSet(), all.toSet())
        }
        val order = (0 until 100).toList()
        assertEquals(listOf(0, 50), QrMultiSchedule.positions(order, 0, 2, true))
        assertEquals(listOf(50, 0), QrMultiSchedule.positions(order, 100, 2, true))
    }

    @Test fun twoLargeSymbolsDecodeInBothOrientations() {
        val tx = QrFileProtocol.encode("sample.txt", "text/plain",
            ByteArray(3000) { (65 + it % 26).toByte() }, QrFileProtocol.Profile.BALANCED)
        val codes = QrMultiSchedule.positions(QrMultiSchedule.order(tx.meta), 0, 2, true).map { tx[it] }
        val tile = 640
        val workers = Executors.newFixedThreadPool(4)
        try {
            for (horizontal in listOf(true, false)) {
                val w = if (horizontal) tile * 2 else tile
                val h = if (horizontal) tile else tile * 2
                val y = ByteArray(w * h) { 0xff.toByte() }
                codes.forEachIndexed { slot, raw ->
                    val qr = QRCodeWriter().encode(raw, BarcodeFormat.QR_CODE, tile, tile,
                        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4))
                    val x0 = if (horizontal) slot * tile else 0
                    val y0 = if (horizontal) 0 else slot * tile
                    for (row in 0 until tile) for (col in 0 until tile) {
                        if (qr[col, row]) y[(y0 + row) * w + x0 + col] = 0
                    }
                }
                assertEquals(codes.toSet(), QrMultiDecoder.decode(y, w, h, workers, false).toSet())
            }
        } finally { workers.shutdownNow() }
    }

    @Test fun copiesPaddedLumaPlaneWithoutChromaOrPadding() {
        val padded = ByteBuffer.wrap(byteArrayOf(99, 1, 2, 99, 99, 3, 4, 99, 99))
        padded.position(1)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), QrMultiDecoder.luminance(padded, 2, 2, 4, 1))
        assertEquals(1, padded.position())
        val strided = ByteBuffer.wrap(byteArrayOf(1, 99, 2, 99, 3, 99, 4))
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), QrMultiDecoder.luminance(strided, 2, 2, 4, 2))
    }
}
