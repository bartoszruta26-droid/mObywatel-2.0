// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Test

class MailAttachmentFileNameTest {
    @Test fun clippingKeepsUnicodePairsIntact() {
        val prefix = "a".repeat(179)
        assertEquals(prefix, safeMailFileName(prefix + "\uD83E\uDD8A.txt"))
        assertEquals("a".repeat(178) + "\uD83E\uDD8A", safeMailFileName("a".repeat(178) + "\uD83E\uDD8A.txt"))
        assertEquals(180, safeMailFileName("a".repeat(190)).length)
    }

    @Test fun existingSanitizationIsPreserved() {
        assertEquals("żółć.txt", safeMailFileName("folder/żółć.txt"))
        assertEquals("zalacznik", safeMailFileName(".."))
        assertEquals("file.txt", safeMailFileName("folder\\file?.txt"))
    }
}
