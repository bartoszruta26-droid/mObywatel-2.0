// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class MailPop3HistoryCursorTest {
    @Test fun boundedPagesPreserveTheOldestKnownMessageBoundary() {
        val pages = mutableListOf<IntRange>()
        val end = pop3OlderHistoryEnd(100, 10, {}) { range ->
            pages.add(range)
            23.takeIf { it in range }
        }
        assertEquals(22, end)
        assertEquals(listOf(1..10, 11..20, 21..30), pages)
    }

    @Test fun missingUidAndEmptyMailboxPreserveHistorySemantics() {
        val pages = mutableListOf<IntRange>()
        assertEquals(23, pop3OlderHistoryEnd(23, 10, {}) {
            pages.add(it)
            null
        })
        assertEquals(listOf(1..10, 11..20, 21..23), pages)
        assertEquals(0, pop3OlderHistoryEnd(0, 10, {}) { error("Unexpected read") })
        assertEquals(0, pop3OlderHistoryEnd(23, 10, {}) { 1 })
    }

    @Test fun cancellationAfterPageReadPreventsFurtherReads() {
        var pages = 0
        assertThrows(CancellationException::class.java) {
            pop3OlderHistoryEnd(100, 10, { if (pages == 1) throw CancellationException() }) {
                pages++
                null
            }
        }
        assertEquals(1, pages)
    }

    @Test fun cancellationBeforeFirstPageDoesNotReadMailbox() {
        var reads = 0
        assertThrows(CancellationException::class.java) {
            pop3OlderHistoryEnd(100, 10, { throw CancellationException() }) {
                reads++
                null
            }
        }
        assertEquals(0, reads)
    }

    @Test fun cancellationAfterFindingKnownUidDoesNotReturnStaleCursor() {
        var reads = 0
        assertThrows(CancellationException::class.java) {
            pop3OlderHistoryEnd(100, 10, { if (reads > 0) throw CancellationException() }) {
                reads++
                5
            }
        }
        assertEquals(1, reads)
    }

    @Test fun maximumIntegerBoundaryDoesNotOverflow() {
        assertEquals(Int.MAX_VALUE, pop3OlderHistoryEnd(Int.MAX_VALUE, Int.MAX_VALUE, {}) { null })
        assertEquals(Int.MAX_VALUE - 1, pop3OlderHistoryEnd(Int.MAX_VALUE, Int.MAX_VALUE, {}) { Int.MAX_VALUE })
    }

    @Test fun invalidInputsAndOutOfPageResultsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            pop3OlderHistoryEnd(-1, 10, {}) { null }
        }
        assertThrows(IllegalArgumentException::class.java) {
            pop3OlderHistoryEnd(10, 0, {}) { null }
        }
        assertThrows(IllegalArgumentException::class.java) {
            pop3OlderHistoryEnd(10, 5, {}) { 6 }
        }
    }

    @Test fun randomizedBoundariesMatchReferenceWithoutOverlappingPages() {
        val random = Random(20261215)
        repeat(20000) {
            val count = random.nextInt(0, 10001)
            val size = random.nextInt(1, 257)
            val known = if (count > 0 && random.nextBoolean()) random.nextInt(1, count + 1) else null
            var last = 0
            val end = pop3OlderHistoryEnd(count, size, {}) { range ->
                assertEquals(last + 1, range.first)
                assertTrue(range.last <= count && range.last - range.first + 1 <= size)
                last = range.last
                known?.takeIf { it in range }
            }
            assertEquals(known?.minus(1) ?: count, end)
            if (known == null) assertEquals(count, last)
        }
    }
}
