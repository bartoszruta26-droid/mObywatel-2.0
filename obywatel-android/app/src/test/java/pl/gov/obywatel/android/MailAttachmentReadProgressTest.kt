// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.*
import org.junit.Test

class MailAttachmentReadProgressTest {
    private class ZeroBulkStream(private val payload: ByteArray) : InputStream() {
        private var position = 0
        private var bulkWithoutProgress = 0
        override fun read(): Int {
            bulkWithoutProgress = 0
            return if (position == payload.size) -1 else payload[position++].toInt() and 255
        }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            check(++bulkWithoutProgress == 1) { "Repeated bulk reads without progress" }
            return 0
        }
    }

    @Test fun readsEveryByteWhenBulkReadReportsZero() {
        val bytes = byteArrayOf(0, 1, -1)
        assertArrayEquals(bytes, readMailBytes(ZeroBulkStream(bytes), 3))
    }

    @Test fun detectsEndOfStreamAtZeroLimit() {
        assertArrayEquals(byteArrayOf(), readMailBytes(ZeroBulkStream(byteArrayOf()), 0))
    }

    @Test fun preservesSizeLimitForFallbackAndOrdinaryReads() {
        val bytes = byteArrayOf(0, 1, -1)
        assertArrayEquals(bytes, readMailBytes(ByteArrayInputStream(bytes), 3))
        assertTrue(runCatching { readMailBytes(ZeroBulkStream(bytes), 2) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { readMailBytes(ByteArrayInputStream(bytes), 2) }.exceptionOrNull() is IllegalArgumentException)
    }
}
