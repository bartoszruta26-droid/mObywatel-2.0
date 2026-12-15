// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QrZlibReceiverTest {
    @Test fun validFrameChecksumAndFileDigestDoNotPermitTrailingBytes() {
        val bytes = "a".repeat(4096).toByteArray()
        val tx = QrFileProtocol.encode("test.txt", "text/plain", bytes, compress = true)
        assertTrue(tx.meta.compressed)
        assertEquals(1, tx.meta.count)
        assertArrayEquals(bytes, requireNotNull(QrFileProtocol.Receiver().accept(tx[0])).bytes)
        val wire = QrFileProtocol.decode(tx[0]).bytes + byteArrayOf(0)
        val padded = QrFileProtocol.Transmission(tx.meta.copy(wireSize = wire.size), wire)
        assertArrayEquals(wire, QrFileProtocol.decode(padded[0]).bytes)
        val failure = runCatching { QrFileProtocol.Receiver().accept(padded[0]) }
        assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
    }
}
