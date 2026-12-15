// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlin.random.Random
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class MailPop3CrossModuleTest {
    @Test fun lookupAndHistoryAgreeOnFirstKnownMessage() {
        val random = Random(878925)
        repeat(12000) {
            val count = random.nextInt(0, 2049)
            val pageSize = random.nextInt(1, 257)
            val known = (1..count).filter { random.nextInt(50) == 0 }.toSet()
            val expected = known.minOrNull()
            val cursor = pop3OlderHistoryEnd(count, pageSize, {}) { range ->
                range.firstOrNull { it in known }
            }
            val actual = pop3FindInPages(count, pageSize, { range ->
                Array(range.count()) { range.first + it }
            }) { it in known }
            assertEquals(expected, actual)
            assertEquals(expected?.minus(1) ?: count, cursor)
        }
    }

    @Test fun lookupPropagatesReadFailuresWithoutReadingLaterPages() {
        repeat(1000) { i ->
            val failure = IllegalStateException("synthetic")
            var calls = 0
            val result = runCatching {
                pop3FindInPages(1000, 1, { range ->
                    calls++
                    if (range.first == i + 1) throw failure
                    arrayOf(range.first)
                }) { false }
            }
            assertSame(failure, result.exceptionOrNull())
            assertEquals(i + 1, calls)
        }
    }

    @Test fun historyCancellationPreventsAllSubsequentPageReads() {
        repeat(1000) { i ->
            var calls = 0
            val result = runCatching {
                pop3OlderHistoryEnd(1000, 1, {
                    if (calls == i) throw CancellationException()
                }) {
                    calls++
                    null
                }
            }
            assertTrue(result.exceptionOrNull() is CancellationException)
            assertEquals(i, calls)
        }
    }
}
