// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailPop3PagePolicyTest {
    private fun rejects(block: () -> Unit) {
        val error = runCatching(block).exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertFalse(error?.message.orEmpty().contains("private"))
    }

    @Test fun countAndRangeMustBeConsistent() {
        assertEquals(0, MailPop3PagePolicy.checkedCount(0))
        rejects { MailPop3PagePolicy.checkedCount(-1) }
        rejects { MailPop3PagePolicy(1, 2, 1) }
        rejects { MailPop3PagePolicy(1, 2, 3) }
        rejects { MailPop3PagePolicy(0, 1, 2) }
    }

    @Test fun badIdentifiersDoNotLeakOrConsumeSequenceNumbers() {
        val page = MailPop3PagePolicy(1, 1, 1)
        for (uid in listOf(null, "", "private x", "private\n", "private\u007f", "privateé", "x".repeat(1025))) {
            rejects { page.accept(1, uid) }
        }
        assertEquals("x".repeat(1024), page.accept(1, "x".repeat(1024)))
    }

    @Test fun sequenceMustMatchAndUidlIsCaseSensitive() {
        val page = MailPop3PagePolicy(8, 9, 2)
        rejects { page.accept(9, "first") }
        page.accept(8, "private")
        rejects { page.accept(9, "private") }
        assertEquals("PRIVATE", page.accept(9, "PRIVATE"))
        rejects { page.accept(10, "extra") }
    }

    @Test fun pagesEndingAtIntMaxDoNotOverflow() {
        for (size in 1..150) {
            val first = Int.MAX_VALUE - size + 1
            val page = MailPop3PagePolicy(first, Int.MAX_VALUE, size)
            repeat(size) { assertEquals("UID-$it", page.accept(first + it, "UID-$it")) }
        }
    }
}
