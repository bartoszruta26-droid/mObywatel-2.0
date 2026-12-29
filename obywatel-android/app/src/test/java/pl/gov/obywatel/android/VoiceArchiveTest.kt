// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class VoiceArchiveTest {
    @Test fun encryptedRoundTripRejectsTruncationAndWrongPassword() = runBlocking {
        val raw = ByteArray(300000) { it.toByte() }
        val password = "test-voice-backup"
        val output = ByteArrayOutputStream()
        VoiceArchive.seal(raw.inputStream(), output, password)
        val data = output.toByteArray()
        val decoded = ByteArrayOutputStream()
        VoiceArchive.open(data.inputStream(), decoded, password)
        assertArrayEquals(raw, decoded.toByteArray())
        assertTrue(runCatching { VoiceArchive.open(data.inputStream(), decoded, "another-password") }.isFailure)
        assertTrue(runCatching { VoiceArchive.open(data.copyOf(data.size - 20).inputStream(), decoded, password) }.isFailure)
    }

    @Test fun wordAndRtfKeepPolishText() {
        val text = "Zażółć gęślą jaźń."
        assertTrue(String(ocrEncoded(text, OcrFormat.DOC), Charsets.UTF_16LE).contains(text))
        assertTrue(String(ocrEncoded(text, OcrFormat.RTF)).contains("\\u380?"))
        assertEquals(text, String(ocrEncoded(text, OcrFormat.TXT)))
        assertEquals(text, String(ocrEncoded(text, OcrFormat.MD)))
    }
}
