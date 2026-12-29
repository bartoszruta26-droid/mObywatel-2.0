// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlinx.coroutines.*

/** Only the playback coroutine edits the queue. Parallel work requires isolated voice sessions. */
internal class Multi8Lookahead<T>(private val scope: CoroutineScope, private val parallel: Boolean = false, private val prepare: suspend (Int) -> T) {
    private val queue = java.util.ArrayDeque<Pair<Int, Deferred<T>>>()

    fun fill(next: Int, end: Int, depth: Int) {
        while (queue.size < depth && next + queue.size < end) {
            val index = next + queue.size
            val previous = if (parallel) null else queue.peekLast()?.second
            val task = scope.async(Dispatchers.Default) {
                previous?.await()
                ensureActive()
                prepare(index)
            }
            queue.addLast(index to task)
        }
    }

    fun take(index: Int): Deferred<T> {
        fill(index, index + 1, 1)
        val (actual, task) = queue.removeFirst()
        check(actual == index)
        return task
    }

    suspend fun prime() { queue.peekFirst()?.second?.join() }
    fun cancel() { queue.forEach { it.second.cancel() }; queue.clear() }
}
