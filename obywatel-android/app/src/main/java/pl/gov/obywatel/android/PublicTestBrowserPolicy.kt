// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Prototype only: exactly two public test origins, no arbitrary URLs or private data. */
internal object PublicTestBrowserPolicy {
    private val roots = mapOf(
        "https://example.com" to "https://example.com/",
        "https://example.com/" to "https://example.com/",
        "https://example.org" to "https://example.org/",
        "https://example.org/" to "https://example.org/"
    )

    fun normalize(url: String): String? = roots[url]

    fun permitsNavigation(url: String, isMainFrame: Boolean, method: String): Boolean =
        isMainFrame && method == "GET" && normalize(url) != null
}
