// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PublicTestBrowserPolicyTest {
    @Test fun exactPublicRootsAreNormalized() {
        for (domain in listOf("example.com", "example.org")) {
            assertEquals("https://$domain/", PublicTestBrowserPolicy.normalize("https://$domain"))
            assertEquals("https://$domain/", PublicTestBrowserPolicy.normalize("https://$domain/"))
        }
    }

    @Test fun arbitraryAndAmbiguousAddressesAreRejected() {
        val bad = listOf("http://example.com/", "file:///data/local/tmp/test", "content://sample/file",
            "javascript:alert(1)", "data:text/html,test", "intent://example.com/",
            "https://example.com.evil.example/", "https://example.com@evil.example/",
            "https://evil.example@example.com/", "https://example.com:443/", "https://example.com./",
            "https://example.com/%2f", "https://example.com/path", "https://example.com/?q=test",
            "https://example.com/#test", "https://example.com/?", "https://127.0.0.1/",
            "https://[::1]/", "https://EXAMPLE.COM/", " https://example.com/",
            "https://example.com/\n", "https://example.com\\@evil.example/", "https://example.com/" + "x".repeat(256))
        for (url in bad) assertNull(url, PublicTestBrowserPolicy.normalize(url))
    }

    @Test fun onlyTopLevelGetToTestRootIsAllowed() {
        assertTrue(PublicTestBrowserPolicy.permitsNavigation("https://example.com/", true, "GET"))
        assertFalse(PublicTestBrowserPolicy.permitsNavigation("https://example.com/", false, "GET"))
        assertFalse(PublicTestBrowserPolicy.permitsNavigation("https://example.com/", true, "POST"))
        assertFalse(PublicTestBrowserPolicy.permitsNavigation("https://example.com/", true, "get"))
        assertFalse(PublicTestBrowserPolicy.permitsNavigation("https://example.com.evil.example/", true, "GET"))
    }
}
