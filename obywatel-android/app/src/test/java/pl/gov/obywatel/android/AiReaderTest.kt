// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AiReaderTest {
    @Test fun splitKeepsTextAndUnicode() {
        val text = "a".repeat(449) + "😀" + " To jest zdanie. ".repeat(120)
        val parts = speechParts(text)
        assertEquals(text, parts.joinToString(""))
        assertTrue(parts.all { it.length <= 450 && !it.last().isHighSurrogate() })
        assertTrue(speechParts("").isEmpty())
    }

    @Test fun commandsAreExplicit() {
        assertEquals("resume", readerCommand(" WZNÓW! "))
        assertEquals("stop", readerCommand("zatrzymaj"))
        assertNull(readerCommand("nie czytaj"))
        assertNull(readerCommand(null))
    }
}
