// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class NfcReaderTest {
    @Test fun polishTextInBothEncodings() {
        for (charset in listOf(Charsets.UTF_8,Charsets.UTF_16)) {
            val prefix = byteArrayOf(if (charset == Charsets.UTF_8) 2 else -126,112,108)
            assertEquals("Łódź",nfcText(prefix + "Łódź".toByteArray(charset)))
        }
        assertNull(nfcText(byteArrayOf(5,1)))
        assertNull(nfcText(byteArrayOf(0,-1)))
        assertNull(nfcText(ByteArray(8193)))
    }
    @Test fun rejectsOtherSchemesAndMisleadingHosts() {
        assertEquals("https://example.org",nfcWeb("https://example.org"))
        for (url in listOf("https://test@other.org","javascript:alert(1)","http://example.org","file:///tmp/x","intent://app"))
            assertNull(nfcWeb(url))
    }
}
