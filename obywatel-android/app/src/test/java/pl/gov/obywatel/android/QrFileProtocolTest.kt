// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.junit.Assert.*
import org.junit.Test

class QrFileProtocolTest {
    @Test fun singleFramePreservesNameMimeAndBinaryBytes() {
        val data = byteArrayOf(0, 1, -1, 13, 37)
        val frame = QrFileProtocol.encode("zaświadczenie.pdf", "application/pdf", data).single()
        val result = requireNotNull(QrFileProtocol.Receiver().accept(frame))
        assertEquals("zaświadczenie.pdf", result.meta.name)
        assertEquals("application/pdf", result.meta.mime)
        assertArrayEquals(data, result.bytes)
    }
    @Test fun recoversTwoMissingDataFramesPerGroupIncludingShortTail() {
        for (profile in QrFileProtocol.Profile.entries) {
            val data = ByteArray(profile.chunk * 14 + 31) { (it * 17 + it / 257).toByte() }
            val tx = QrFileProtocol.encode("obraz.png", "image/png", data, profile)
            val lost = setOf(1, 9, 12, 14)
            val r = QrFileProtocol.Receiver()
            var result: QrFileProtocol.Received? = null
            tx.reversed().forEach { raw ->
                val f = QrFileProtocol.decode(raw)
                if (f.kind != 0 || f.index !in lost) {
                    if (result == null) result = r.accept(raw)
                }
            }
            assertArrayEquals(data, requireNotNull(result).bytes)
            assertTrue(r.recovered >= lost.size)
        }
    }
    @Test fun weightedParityAloneRepairsSingleLoss() {
        val data = ByteArray(2100) { it.toByte() }
        val tx = QrFileProtocol.encode("x", "application/octet-stream", data)
        val r = QrFileProtocol.Receiver()
        var result: QrFileProtocol.Received? = null
        tx.forEach { raw ->
            val f = QrFileProtocol.decode(raw)
            if (f.kind != 1 && !(f.kind == 0 && f.index == 1)) result = r.accept(raw)
        }
        assertArrayEquals(data, requireNotNull(result).bytes)
    }
    @Test fun threeLossesRequireSelectiveRetransmissionAndDuplicatesDoNotAdvance() {
        val data = ByteArray(1350 * 24 + 8) { (it * 19).toByte() }
        val tx = QrFileProtocol.encode("x.pdf", "application/pdf", data)
        val r = QrFileProtocol.Receiver()
        val missing = setOf(0, 2, 4)
        tx.forEach { raw ->
            val f = QrFileProtocol.decode(raw)
            if (f.kind != 0 || f.index !in missing) assertNull(r.accept(raw))
        }
        assertEquals(missing.toList().sorted(), r.missing())
        val before = r.progress
        r.accept(tx[1]); assertEquals(before, r.progress); assertTrue(r.duplicates > 0)
        val repair = QrFileProtocol.repairRequest(tx.meta, r.missing())
        val indices = QrFileProtocol.repairIndices(tx.meta, repair)
        assertEquals((0..13).toList(), indices)
        var result: QrFileProtocol.Received? = null
        indices.forEach { if (result == null) result = r.accept(tx[it]) }
        assertArrayEquals(data, requireNotNull(result).bytes)
        val another = QrFileProtocol.encode("y", "application/pdf", byteArrayOf(1))
        assertTrue(runCatching { QrFileProtocol.repairIndices(another.meta, repair) }.isFailure)
    }
    @Test fun rejectsEmptyOversizedCorruptAndForeignFrames() {
        assertTrue(runCatching { QrFileProtocol.encode("x", "image/png", ByteArray(0)) }.isFailure)
        assertTrue(runCatching { QrFileProtocol.encode("x", "image/png", ByteArray(QrFileProtocol.MAX_BYTES + 1)) }.isFailure)
        val tx = QrFileProtocol.encode("x", "image/png", ByteArray(2000))
        val r = QrFileProtocol.Receiver()
        assertNull(r.accept(tx.first()))
        val bad = tx[1].dropLast(1) + if (tx[1].last() == '0') "1" else "0"
        assertTrue(runCatching { r.accept(bad) }.isFailure)
        assertTrue(runCatching { r.accept(QrFileProtocol.encode("y", "image/png", byteArrayOf(1)).single()) }.isFailure)
        assertEquals(1, r.progress)
    }
    @Test fun compressionPreservesOriginalBytesAndSkipsIncompressibleFiles() {
        val data = ByteArray(1024 * 1024) { (it % 13).toByte() }
        val tx = QrFileProtocol.encode("x.txt", "text/plain", data, compress = true)
        assertTrue(tx.meta.compressed)
        assertTrue(tx.meta.wireSize < tx.meta.size / 10)
        val r = QrFileProtocol.Receiver()
        var result: QrFileProtocol.Received? = null
        tx.forEach { if (result == null) result = r.accept(it) }
        assertArrayEquals(data, requireNotNull(result).bytes)
        val random = ByteArray(32 * 1024).also { java.util.Random(23).nextBytes(it) }
        val unchanged = QrFileProtocol.encode("random.bin", "application/octet-stream", random, compress = true)
        assertFalse(unchanged.meta.compressed)
        assertEquals(random.size, unchanged.meta.wireSize)
    }
    @Test fun supportsFullTenMiBAndAllWorstCaseQrPayloadsFit() {
        val bytes = ByteArray(QrFileProtocol.MAX_BYTES) { (it * 31 + it / 997).toByte() }
        val tx = QrFileProtocol.encode("../../żółć.png", "image/png", bytes, QrFileProtocol.Profile.DENSE)
        assertEquals("żółć.png", tx.meta.name)
        val r = QrFileProtocol.Receiver()
        var result: QrFileProtocol.Received? = null
        tx.forEach { if (result == null) result = r.accept(it) }
        assertArrayEquals(bytes, requireNotNull(result).bytes)
        for (profile in QrFileProtocol.Profile.entries) {
            val frame = QrFileProtocol.encode("ą".repeat(100), "application/" + "a".repeat(68),
                ByteArray(profile.chunk), profile).single()
            val matrix = QRCodeWriter().encode(frame, BarcodeFormat.QR_CODE, 1, 1,
                mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.valueOf(profile.correction), EncodeHintType.MARGIN to 4))
            assertTrue(matrix.width <= 185)
            assertNotNull(QrFileProtocol.Receiver().accept(frame))
        }
    }
}
