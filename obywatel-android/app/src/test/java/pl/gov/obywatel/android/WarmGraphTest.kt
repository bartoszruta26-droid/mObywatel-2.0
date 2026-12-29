// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class WarmGraphTest {
    private class Graph : AutoCloseable {
        var closed = 0
        override fun close() { closed++ }
    }

    @Test fun reuseWithinRequestAndReleaseOnChange() = runBlocking {
        val cache = WarmGraph<Graph>()
        val first = cache.run("cpu/2", ::Graph) { it }
        assertSame(first, cache.run("cpu/2", ::Graph) { it })
        val second = cache.run("cpu/4", ::Graph) { it }
        assertEquals(1, first.closed)
        cache.close()
        cache.close()
        assertEquals(1, second.closed)
    }

    @Test fun errorAndProbeNeverPinResources() = runBlocking {
        val cache = WarmGraph<Graph>()
        val graph = Graph()
        val failure = runCatching { cache.run<Unit>("q4", { graph }) { error("failed") } }
        assertTrue(failure.isFailure)
        assertEquals(1, graph.closed)
        val probe = cache.run(null, ::Graph) { it }
        assertEquals(1, probe.closed)
    }
}
