// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

internal fun multi8Groups(threads: Int, remaining: Int, spare: Long, cpu: Boolean): List<Int> {
    val total = threads.coerceIn(1,7)
    if (!cpu || total < 4 || remaining < 2 || spare < 1400000000L) return emptyList()
    return listOf((total+1)/2,total/2)
}

internal class Multi8Workers : AutoCloseable {
    private val models = mutableListOf<Multi8>()
    private val free = Channel<Multi8>(2)
    val parallel get() = models.size == 2

    suspend fun open(c: Context, style: ReaderStyle, remaining: Int) = withContext(Dispatchers.Default) {
        val manager = c.getSystemService(android.app.ActivityManager::class.java)
        val ram = android.app.ActivityManager.MemoryInfo()
        manager.getMemoryInfo(ram)
        val groups = multi8Groups(style.threads,remaining,ram.availMem-ram.threshold,
            !ram.lowMemory && (Multi8.stockEngine(c) ?: "CPU") == "CPU")
        try {
            for (threads in groups) {
                ensureActive()
                manager.getMemoryInfo(ram)
                if (ram.lowMemory || ram.availMem-ram.threshold < 950000000L) break
                val model = Multi8.openCpuWorker(c,threads)
                models.add(model)
                check(free.trySend(model).isSuccess)
            }
        } catch (e: CancellationException) { throw e }
        catch (_: ai.onnxruntime.OrtException) { /* release and use the standard single session */ }
        finally { if (!parallel) close() }
    }

    suspend fun <T> useNext(block: suspend (Multi8) -> T): T {
        val worker = free.receive()
        return try { block(worker) } finally {
            // Closing the pool during cancellation must not mask the original exception.
            val returned = free.trySend(worker)
            check(returned.isSuccess || returned.isClosed)
        }
    }

    override fun close() {
        free.close()
        models.forEach { it.close() }
        models.clear()
    }
}
