// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QrFileProtocolTest {
    @Test fun singleFramePreservesPolishNameMimeAndBinaryBytes() {
        val data = byteArrayOf(0, 1, -1, 13, 37)
        val frame = QrFileProtocol.encode("zaświadczenie.pdf", "application/pdf", data).single()
        val result = requireNotNull(QrFileProtocol.Receiver().accept(frame))
        assertEquals("zaświadczenie.pdf", result.meta.name)
        assertEquals("application/pdf", result.meta.mime)
        assertArrayEquals(data, result.bytes)
    }
    @Test fun largestFileReassemblesOutOfOrderWithDuplicates() {
        val data = ByteArray(QrFileProtocol.MAX_BYTES) { (it * 17).toByte() }
        val frames = QrFileProtocol.encode("obraz.png", "image/png", data)
        assertEquals(110, frames.size)
        val receiver = QrFileProtocol.Receiver()
        assertNull(receiver.accept(frames.last()))
        assertNull(receiver.accept(frames.last()))
        assertEquals(1, receiver.progress)
        var result: QrFileProtocol.Received? = null
        frames.dropLast(1).reversed().forEach { result = receiver.accept(it) }
        assertArrayEquals(data, requireNotNull(result).bytes)
    }
    @Test fun rejectsOversizeEmptyMalformedAndForeignSession() {
        assertTrue(runCatching { QrFileProtocol.encode("x", "image/png", ByteArray(0)) }.isFailure)
        assertTrue(runCatching { QrFileProtocol.encode("x", "image/png", ByteArray(65537)) }.isFailure)
        assertTrue(runCatching { QrFileProtocol.decode("OWDF1.invalid") }.isFailure)
        val r = QrFileProtocol.Receiver()
        val a = QrFileProtocol.encode("a", "image/png", ByteArray(601))
        val b = QrFileProtocol.encode("b", "image/png", ByteArray(601))
        assertNull(r.accept(a.first()))
        assertTrue(runCatching { r.accept(b.last()) }.isFailure)
        r.reset()
        assertNull(r.accept(b.last()))
        assertNotNull(r.accept(b.first()))
    }
    @Test fun rejectsCorruptPayloadAndConflictingDuplicate() {
        val frames = QrFileProtocol.encode("x.doc", "application/msword", ByteArray(601))
        val damaged = frames.last().substringBeforeLast('.') + ".AQ"
        val r = QrFileProtocol.Receiver()
        assertNull(r.accept(frames.first()))
        assertTrue(runCatching { r.accept(damaged) }.isFailure)
        assertTrue(runCatching { r.accept(frames.last()) }.isFailure)
    }
    @Test fun removesPathTraversalAndKeepsFramesBounded() {
        val frame = QrFileProtocol.encode("../../żółć.png", "image/png", byteArrayOf(1)).single()
        assertEquals("żółć.png", QrFileProtocol.decode(frame).meta.name)
        val largest = QrFileProtocol.encode("ą".repeat(100), "application/octet-stream", ByteArray(600)).single()
        assertTrue(largest.length <= 1600)
        assertNotNull(QrFileProtocol.Receiver().accept(largest))
    }
}
