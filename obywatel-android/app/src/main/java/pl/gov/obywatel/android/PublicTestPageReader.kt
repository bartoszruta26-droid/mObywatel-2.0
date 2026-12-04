// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Bounded decoded HTML for the test viewer; no file, DOM or credential import. */
internal object PublicTestPageReader {
    const val MAX_BYTES = 262_144

    fun read(input: InputStream, charset: String): String {
        val encoding = when (charset) {
            "UTF-8" -> Charsets.UTF_8
            "US-ASCII" -> Charsets.US_ASCII
            else -> throw IllegalArgumentException("Unsupported charset")
        }
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(count > 0 && count <= MAX_BYTES - output.size()) { "Invalid or oversized test page" }
            output.write(buffer, 0, count)
        }
        return encoding.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(output.toByteArray())).toString()
    }
}
