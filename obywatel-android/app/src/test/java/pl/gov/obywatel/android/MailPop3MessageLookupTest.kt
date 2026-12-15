// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class MailPop3MessageLookupTest {
    @Test fun lookupStopsAtFirstMatchingPage() {
        val pages = mutableListOf<IntRange>()
        val result = pop3FindInPages(100, 10, { range ->
            pages.add(range)
            range.toList().toTypedArray()
        }) { it == 23 }
        assertEquals(23, result)
        assertEquals(listOf(1..10, 11..20, 21..30), pages)
    }

    @Test fun emptyAndMissingMessagesReturnNull() {
        assertNull(pop3FindInPages<Int>(0, 10, { error("Unexpected read") }) { true })
        assertNull(pop3FindInPages(23, 10, { it.toList().toTypedArray() }) { it == 24 })
    }

    @Test fun numericLimitsAndInvalidPages() {
        assertEquals(Int.MAX_VALUE, pop3FindInPages(Int.MAX_VALUE, Int.MAX_VALUE, {
            arrayOf(it.last)
        }) { it == Int.MAX_VALUE })
        assertThrows(IllegalArgumentException::class.java) {
            pop3FindInPages(1, 1, { arrayOf(1, 2) }) { false }
        }
        assertThrows(IllegalArgumentException::class.java) {
            pop3FindInPages(-1, 1, { arrayOf(1) }) { false }
        }
        assertThrows(IllegalArgumentException::class.java) {
            pop3FindInPages(1, 0, { arrayOf(1) }) { false }
        }
    }

    @Test fun randomizedLookupMatchesReference() {
        val random = Random(20261215)
        repeat(10000) {
            val count = random.nextInt(0, 2001)
            val size = random.nextInt(1, 151)
            val target = random.nextInt(0, count + 2)
            var last = 0
            val found = pop3FindInPages(count, size, { range ->
                assertEquals(last + 1, range.first)
                assertTrue(range.last <= count && range.count() <= size)
                last = range.last
                range.toList().toTypedArray()
            }) { it == target }
            assertEquals(target.takeIf { it in 1..count }, found)
            if (found == null) assertEquals(count, last)
            else assertTrue(last >= found)
        }
    }
}
