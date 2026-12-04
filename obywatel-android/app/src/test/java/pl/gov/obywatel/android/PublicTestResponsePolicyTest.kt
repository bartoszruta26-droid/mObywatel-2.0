// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PublicTestResponsePolicyTest {
    private val root = "https://example.com/"
    private fun accepts(expected: String = root, actual: String = root,
        method: String = "GET", status: Int = 200, prior: Boolean = false,
        type: String? = "text", subtype: String? = "html", length: Long = 120,
        charset: String = "UTF-8") = PublicTestResponsePolicy.accepts(
        expected, actual, method, status, prior, type, subtype, length, charset)

    @Test fun exactPublicHtmlAccepted() = assertTrue(accepts())
    @Test fun secondPublicRootAccepted() = assertTrue(accepts(expected = "https://example.org/", actual = "https://example.org/"))
    @Test fun mismatchedOriginRejected() = assertFalse(accepts(actual = "https://example.org/"))
    @Test fun unknownExpectedOriginRejected() = assertFalse(accepts(expected = "https://other.invalid/", actual = "https://other.invalid/"))
    @Test fun noncanonicalRootRejected() = assertFalse(accepts(expected = "https://example.com", actual = "https://example.com"))
    @Test fun queryAndPathRejected() {
        assertFalse(accepts(actual = root + "?q=1"))
        assertFalse(accepts(actual = root + "page"))
    }
    @Test fun methodMustBeGet() = assertFalse(accepts(method = "POST"))
    @Test fun redirectHistoryRejected() = assertFalse(accepts(prior = true))
    @Test fun non200ResponsesRejected() {
        for (code in listOf(204, 301, 302, 307, 401, 403, 404, 500)) assertFalse(accepts(status = code))
    }
    @Test fun onlyHtmlMediaTypeAccepted() {
        assertFalse(accepts(type = null, subtype = null))
        assertFalse(accepts(type = "application", subtype = "pdf"))
        assertFalse(accepts(subtype = "plain"))
    }
    @Test fun boundedLength() {
        for (size in listOf(-1L, 0L, 262144L)) assertTrue(accepts(length = size))
        for (size in listOf(-2L, 262145L, Long.MAX_VALUE)) assertFalse(accepts(length = size))
    }
    @Test fun onlySupportedCharsetsAccepted() {
        assertTrue(accepts(charset = "US-ASCII"))
        assertFalse(accepts(charset = "UTF-16"))
        assertFalse(accepts(charset = "ISO-8859-1"))
    }
}
