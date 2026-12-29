// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.junit.Assert.*
import org.junit.Test

class Multi8WorkersTest {
    @Test fun threadBudgetAndMemory() {
        assertEquals(listOf(4,3),multi8Groups(7,3,2000000000L,true))
        for (n in 4..7) assertEquals(n,multi8Groups(n,4,2000000000L,true).sum())
        assertTrue(multi8Groups(7,3,500000000L,true).isEmpty())
        assertTrue(multi8Groups(7,3,2000000000L,false).isEmpty())
        assertTrue(multi8Groups(7,1,2000000000L,true).isEmpty())
    }

    @Test fun freeLaneCanPassSlowFirstFragmentWithoutChangingPlaybackOrder() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        val lanes = Semaphore(2)
        val queue = Multi8Lookahead(this,true) { i ->
            lanes.withPermit {
                if (i==5) { started.complete(Unit); gate.await() }
                if (i==7) finished.complete(Unit)
                i
            }
        }
        queue.fill(5,6,1)
        withTimeout(5000L) { started.await() }
        queue.fill(5,8,3)
        withTimeout(5000L) { finished.await() }
        gate.complete(Unit)
        assertEquals(listOf(5,6,7),(5..7).map { queue.take(it).await() })
    }
}
