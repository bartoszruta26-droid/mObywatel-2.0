// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** One synthesis request owns these resources. Access is serialized by the voice engine. */
internal class SpeakerCache<T : AutoCloseable> : AutoCloseable {
    private data class Entry<T>(val revision: Long, val value: T)
    private val entries = LinkedHashMap<Int, Entry<T>>(2, .75f, true)
    private var closed = false

    suspend fun acquire(slot: Int, revision: Long, build: suspend () -> T): T {
        check(!closed)
        val old = entries[slot]
        if (old != null && old.revision == revision) return old.value
        entries.remove(slot)?.value?.close()
        if (entries.size >= 2) entries.remove(entries.keys.first())?.value?.close()
        val value = build()
        entries[slot] = Entry(revision, value)
        return value
    }

    override fun close() {
        if (closed) return
        closed = true
        val pending = entries.values.toList()
        entries.clear()
        var failure: Exception? = null
        for (entry in pending) {
            try { entry.value.close() }
            catch (e: Exception) { if (failure == null) failure = e }
        }
        failure?.let { throw it }
    }
}
