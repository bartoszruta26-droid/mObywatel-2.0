// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailAttachmentMimeTypeTest {
    @Test fun preservesValidRestrictedNamesAndDiscardsParameters() {
        assertEquals("image/jpeg", safeMailMimeType("IMAGE/JPEG"))
        assertEquals("text/plain", safeMailMimeType("text/plain; charset=UTF-8"))
        assertEquals("application/vnd.example+json", safeMailMimeType("application/vnd.example+json"))
        assertEquals("application/x-a&b", safeMailMimeType("application/x-a&b"))
        assertEquals("application/x-a\$b", safeMailMimeType("application/x-a\$b"))
    }

    @Test fun invalidNamesUseExistingFallback() {
        val fallback = "application/octet-stream"
        listOf(null, "application/x sample", "image/", "image/*", "image/" + "a".repeat(122)).forEach {
            assertEquals(fallback, safeMailMimeType(it))
        }
        assertEquals("image/" + "a".repeat(121), safeMailMimeType("image/" + "a".repeat(121)))
    }
}
