// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class Multi8LookaheadTest {
    @Test fun preparesAheadSeriallyAndResumesAtOffset() = runBlocking {
        val seen = mutableListOf<Int>()
        val done = CompletableDeferred<Unit>()
        val pending = Multi8Lookahead(this) { i ->
            delay(3)
            seen.add(i)
            if (i == 6) done.complete(Unit)
            i
        }
        pending.fill(4, 10, 3)
        withTimeout(5000L) { done.await() }
        assertEquals(listOf(4,5,6), seen)
        for (i in 4..9) {
            assertEquals(i, pending.take(i).await())
            pending.fill(i+1, 10, 3)
        }
        assertEquals((4..9).toList(), seen)
    }

    @Test fun cancellationStopsTheQueue() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val pending = Multi8Lookahead<Unit>(this) { i ->
            check(i == 0)
            started.complete(Unit)
            awaitCancellation()
        }
        pending.fill(0, 3, 3)
        withTimeout(5000L) { started.await() }
        pending.cancel()
    }

    @Test fun failedLookaheadPreservesPreviousItem() = runBlocking {
        supervisorScope {
            val pending = Multi8Lookahead(this) { i -> check(i == 0); i }
            pending.fill(0, 3, 3)
            assertEquals(0, pending.take(0).await())
            pending.prime()
            assertTrue(runCatching { pending.take(1).await() }.isFailure)
            pending.cancel()
        }
    }

    @Test fun silenceOnlyWhenRequested() {
        assertEquals(0, readerGap(ReaderStyle(), "Tak."))
        assertEquals(140, readerGap(ReaderStyle(sentenceGap=140), "Tak."))
    }
}
