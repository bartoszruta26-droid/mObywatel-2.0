// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class PublicTestPageReaderTest {
    private fun read(bytes: ByteArray, charset: String = "UTF-8") =
        PublicTestPageReader.read(ByteArrayInputStream(bytes), charset)

    @Test fun utf8HtmlAccepted() = assertEquals("<p>test</p>", read("<p>test</p>".toByteArray()))
    @Test fun utf8PolishAccepted() = assertEquals("Zażółć", read("Zażółć".toByteArray()))
    @Test fun asciiAccepted() = assertEquals("plain", read("plain".toByteArray(), "US-ASCII"))
    @Test fun malformedUtf8Rejected() {
        assertThrows(java.nio.charset.CharacterCodingException::class.java) { read(byteArrayOf(0xff.toByte())) }
    }
    @Test fun nonAsciiBytesRejectedForAscii() {
        assertThrows(java.nio.charset.CharacterCodingException::class.java) { read("Zażółć".toByteArray(), "US-ASCII") }
    }
    @Test fun unsupportedCharsetRejected() {
        assertThrows(IllegalArgumentException::class.java) { read("x".toByteArray(), "ISO-8859-1") }
    }
    @Test fun exactByteLimitAccepted() {
        assertEquals(PublicTestPageReader.MAX_BYTES, read(ByteArray(PublicTestPageReader.MAX_BYTES) { 65 }).length)
    }
    @Test fun largerPageRejected() {
        assertThrows(IllegalArgumentException::class.java) { read(ByteArray(PublicTestPageReader.MAX_BYTES + 1) { 65 }) }
    }
}
