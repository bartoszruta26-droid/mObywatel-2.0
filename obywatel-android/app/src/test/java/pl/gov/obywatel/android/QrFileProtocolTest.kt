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
        val data = "Zażółć gęślą jaźń".toByteArray()
        val frame = QrFileProtocol.encode("zaświadczenie.txt", "text/plain", data).single()
        val result = requireNotNull(QrFileProtocol.Receiver().accept(frame))
        assertEquals("zaświadczenie.txt", result.meta.name)
        assertEquals("text/plain", result.meta.mime)
        assertArrayEquals(data, result.bytes)
    }
    @Test fun recoversTwoMissingDataFramesPerGroupIncludingShortTail() {
        for (profile in QrFileProtocol.Profile.entries) {
            val data = ByteArray(profile.chunk * 14 + 31) { (33 + (it * 17 + it / 257) % 94).toByte() }
            val tx = QrFileProtocol.encode("tekst.md", "text/markdown", data, profile)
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
        val data = ByteArray(2100) { (33 + it % 94).toByte() }
        val tx = QrFileProtocol.encode("x.txt", "application/octet-stream", data)
        val r = QrFileProtocol.Receiver()
        var result: QrFileProtocol.Received? = null
        tx.forEach { raw ->
            val f = QrFileProtocol.decode(raw)
            if (f.kind != 1 && !(f.kind == 0 && f.index == 1)) result = r.accept(raw)
        }
        assertArrayEquals(data, requireNotNull(result).bytes)
    }
    @Test fun threeLossesRequireSelectiveRetransmissionAndDuplicatesDoNotAdvance() {
        val data = ByteArray(1350 * 24 + 8) { (33 + (it * 19) % 94).toByte() }
        val tx = QrFileProtocol.encode("x.txt", "text/plain", data)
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
        val another = QrFileProtocol.encode("y.txt", "text/plain", byteArrayOf(65))
        assertTrue(runCatching { QrFileProtocol.repairIndices(another.meta, repair) }.isFailure)
    }
    @Test fun rejectsEmptyOversizedCorruptAndForeignFrames() {
        assertTrue(runCatching { QrFileProtocol.encode("x.txt", "text/plain", ByteArray(0)) }.isFailure)
        assertTrue(runCatching { QrFileProtocol.encode("x.txt", "text/plain", ByteArray(QrFileProtocol.MAX_BYTES + 1) { 65 }) }.isFailure)
        val tx = QrFileProtocol.encode("x.txt", "text/plain", ByteArray(2000) { 65 })
        val r = QrFileProtocol.Receiver()
        assertNull(r.accept(tx.first()))
        val bad = tx[1].dropLast(1) + if (tx[1].last() == '0') "1" else "0"
        assertTrue(runCatching { r.accept(bad) }.isFailure)
        assertTrue(runCatching { r.accept(QrFileProtocol.encode("y.txt", "text/plain", byteArrayOf(65)).single()) }.isFailure)
        assertEquals(1, r.progress)
    }
    @Test fun compressionPreservesOriginalBytesAndSkipsIncompressibleFiles() {
        val data = ByteArray(QrFileProtocol.MAX_BYTES) { (65 + it % 13).toByte() }
        val tx = QrFileProtocol.encode("x.txt", "text/plain", data, compress = true)
        assertTrue(tx.meta.compressed)
        assertTrue(tx.meta.wireSize < tx.meta.size / 10)
        val r = QrFileProtocol.Receiver()
        var result: QrFileProtocol.Received? = null
        tx.forEach { if (result == null) result = r.accept(it) }
        assertArrayEquals(data, requireNotNull(result).bytes)
        val random = "Krótki tekst bez powtórzeń.".toByteArray()
        val unchanged = QrFileProtocol.encode("random.txt", "text/plain", random, compress = true)
        assertFalse(unchanged.meta.compressed)
        assertEquals(random.size, unchanged.meta.wireSize)
    }
    @Test fun evenSmallBeneficialCompressionIsRetained() {
        val data = "ABCD".repeat(8).toByteArray()
        val tx = QrFileProtocol.encode("short.md", "text/markdown", data, compress = true)
        assertTrue(tx.meta.compressed)
        assertTrue(tx.meta.wireSize < data.size)
        assertTrue(data.size - tx.meta.wireSize < 32)
        assertArrayEquals(data, requireNotNull(QrFileProtocol.Receiver().accept(tx.single())).bytes)
    }
    @Test fun supportsMaximumWireSizeAndAllQrPayloadsFit() {
        val bytes = ByteArray(QrFileProtocol.MAX_WIRE_BYTES) { (33 + (it * 31 + it / 997) % 94).toByte() }
        val tx = QrFileProtocol.encode("../../żółć.txt", "text/plain", bytes, QrFileProtocol.Profile.DENSE)
        assertEquals("żółć.txt", tx.meta.name)
        val r = QrFileProtocol.Receiver()
        var result: QrFileProtocol.Received? = null
        tx.forEach { if (result == null) result = r.accept(it) }
        assertArrayEquals(bytes, requireNotNull(result).bytes)
        for (profile in QrFileProtocol.Profile.entries) {
            val frame = QrFileProtocol.encode("ą".repeat(100) + ".txt", "text/plain",
                ByteArray(profile.chunk) { 65 }, profile).single()
            val matrix = QRCodeWriter().encode(frame, BarcodeFormat.QR_CODE, 1, 1,
                mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.valueOf(profile.correction), EncodeHintType.MARGIN to 4))
            assertTrue(matrix.width <= 185)
            assertNotNull(QrFileProtocol.Receiver().accept(frame))
        }
    }
    @Test fun allowsOnlyRequestedFormatsAndChecksTheirContent() {
        val text = "Przykładowy tekst".toByteArray()
        for ((extension, mime) in listOf("txt" to "text/plain", "md" to "text/markdown", "csv" to "text/csv")) {
            assertArrayEquals(text, requireNotNull(QrFileProtocol.Receiver().accept(QrFileProtocol.encode("test.$extension", mime, text).single())).bytes)
        }
        val xml = "<root/>".toByteArray()
        assertNotNull(QrFileProtocol.Receiver().accept(QrFileProtocol.encode("test.xml", "text/xml", xml).single()))
        val svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".toByteArray()
        assertNotNull(QrFileProtocol.Receiver().accept(QrFileProtocol.encode("test.svg", "image/svg+xml", svg).single()))
        assertTrue(runCatching { QrFileProtocol.encode("test.svg", "image/svg+xml", ByteArray(QrFileProtocol.MAX_SVG_BYTES + 1) { 65 }, compress = true) }.isFailure)
        for (extension in listOf("pdf", "png", "jpg", "zip", "apk", "exe", "docm")) {
            assertTrue(runCatching { QrFileProtocol.encode("test.$extension", "application/octet-stream", text) }.isFailure)
        }
        assertTrue(runCatching { QrFileProtocol.encode("fake.txt", "text/plain", byteArrayOf(0, 1, -1)) }.isFailure)
        assertTrue(runCatching { QrFileProtocol.encode("fake.doc", "application/msword", text) }.isFailure)
        assertTrue(runCatching { QrFileProtocol.encode("fake.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", text) }.isFailure)
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { zip ->
            for (name in listOf("[Content_Types].xml", "word/document.xml")) {
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write("<test/>".toByteArray())
                zip.closeEntry()
            }
        }
        val docx = out.toByteArray()
        assertArrayEquals(docx, requireNotNull(QrFileProtocol.Receiver().accept(QrFileProtocol.encode("test.docx", "application/octet-stream", docx).single())).bytes)
        assertTrue(runCatching { QrFileProtocol.encode("large.txt", "text/plain", ByteArray(QrFileProtocol.MAX_WIRE_BYTES + 1) { 65 }) }.isFailure)
    }
}
