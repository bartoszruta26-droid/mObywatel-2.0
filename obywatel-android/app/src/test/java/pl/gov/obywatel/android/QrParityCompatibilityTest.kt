// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QrParityCompatibilityTest {
    private fun multiply(a0: Int, b0: Int): Int {
        var a = a0
        var b = b0
        var result = 0
        while (b != 0) {
            if ((b and 1) != 0) result = result xor a
            a = (a shl 1) xor if ((a and 128) != 0) 0x11d else 0
            b = b ushr 1
        }
        return result
    }

    @Test fun parityMatchesReferenceAcrossProfilesAndShortTails() {
        for (profile in QrFileProtocol.Profile.entries) {
            val chunk = profile.chunk
            for (size in listOf(1, chunk, chunk + 1, 12 * chunk - 1, 12 * chunk, 12 * chunk + 1, 14 * chunk + 31, QrFileProtocol.MAX_WIRE_BYTES)) {
                val data = ByteArray(size) { (33 + (it * 17 + it / 257) % 94).toByte() }
                val tx = QrFileProtocol.encode("text.txt", "text/plain", data, profile)
                val frames = tx.map(QrFileProtocol::decode)
                val parts = frames.filter { it.kind == 0 }.associateBy { it.index }
                for (frame in frames.filter { it.kind != 0 }) {
                    val expected = ByteArray(chunk)
                    val start = frame.index * QrFileProtocol.GROUP
                    val end = minOf(start + QrFileProtocol.GROUP, tx.meta.count)
                    for (part in start until end) {
                        val bytes = requireNotNull(parts[part]).bytes
                        val coefficient = if (frame.kind == 1) 1 else part - start + 1
                        for (i in bytes.indices) {
                            expected[i] = (expected[i].toInt() xor multiply(bytes[i].toInt() and 255, coefficient)).toByte()
                        }
                    }
                    assertArrayEquals(expected, frame.bytes)
                }
                val receiver = QrFileProtocol.Receiver()
                var received: QrFileProtocol.Received? = null
                for (raw in tx) if (received == null) received = receiver.accept(raw)
                assertArrayEquals(data, requireNotNull(received).bytes)
            }
        }
    }

    @Test fun weightedParityMatchesReferenceForCompressedPayloads() {
        val data = ByteArray(100000) { (33 + (it * 17 + it / 257) % 94).toByte() }
        val tx = QrFileProtocol.encode("text.txt", "text/plain", data, QrFileProtocol.Profile.ROBUST, compress = true)
        assertTrue(tx.meta.compressed)
        val frames = tx.map(QrFileProtocol::decode)
        val parts = frames.filter { it.kind == 0 }.associateBy { it.index }
        for (frame in frames.filter { it.kind != 0 }) {
            val expected = ByteArray(tx.meta.profile.chunk)
            val start = frame.index * QrFileProtocol.GROUP
            for (part in start until minOf(start + QrFileProtocol.GROUP, tx.meta.count)) {
                val bytes = requireNotNull(parts[part]).bytes
                val coefficient = if (frame.kind == 1) 1 else part - start + 1
                for (i in bytes.indices) expected[i] = (expected[i].toInt() xor multiply(bytes[i].toInt() and 255, coefficient)).toByte()
            }
            assertArrayEquals(expected, frame.bytes)
        }
        val receiver = QrFileProtocol.Receiver()
        var received: QrFileProtocol.Received? = null
        for (raw in tx) if (received == null) received = receiver.accept(raw)
        assertArrayEquals(data, requireNotNull(received).bytes)
    }
}
