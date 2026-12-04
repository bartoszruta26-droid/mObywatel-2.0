// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PublicTestBrowserHistoryTest {
    private val history = PublicTestBrowserHistory(3)

    @Test fun initialHistoryIsEmpty() {
        assertNull(history.current)
        assertFalse(history.canBack)
        assertFalse(history.canForward)
    }

    @Test fun rejectedUrlDoesNotChangeHistory() {
        history.open("https://example.com")
        assertNull(history.open("https://other.invalid"))
        assertEquals("https://example.com/", history.current)
        assertEquals(1, history.size)
    }

    @Test fun backAndForwardNavigateCanonicalRoots() {
        history.open("https://example.com")
        history.open("https://example.org")
        assertEquals("https://example.com/", history.back())
        assertTrue(history.canForward)
        assertEquals("https://example.org/", history.forward())
        assertFalse(history.canForward)
    }

    @Test fun openingSameRootDoesNotDiscardForwardHistory() {
        history.open("https://example.com")
        history.open("https://example.org")
        history.back()
        history.open("https://example.com/")
        assertTrue(history.canForward)
        assertFalse(history.canBack)
    }

    @Test fun historyIsBounded() {
        repeat(5) {
            history.open(if (it % 2 == 0) "https://example.com" else "https://example.org")
        }
        assertEquals(3, history.size)
        assertEquals("https://example.org/", history.back())
        assertEquals("https://example.com/", history.back())
        assertNull(history.back())
    }
}
