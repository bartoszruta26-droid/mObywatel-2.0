// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Metadata gate for the offline viewer; the stream reader still enforces the actual byte limit. */
internal object PublicTestResponsePolicy {
    fun accepts(expectedUrl: String, actualUrl: String, method: String, status: Int,
        hasPriorResponse: Boolean, type: String?, subtype: String?, length: Long,
        charset: String): Boolean =
        PublicTestBrowserPolicy.normalize(expectedUrl) == expectedUrl &&
            actualUrl == expectedUrl && method == "GET" && status == 200 && !hasPriorResponse &&
            type == "text" && subtype == "html" && length in -1L..PublicTestPageReader.MAX_BYTES.toLong() &&
            charset in setOf("UTF-8", "US-ASCII")
}
