// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Single owner, serialized by the voice engine. No text, tokens or KV state. */
internal class WarmGraph<T : AutoCloseable> : AutoCloseable {
    private var current: T? = null
    private var signature: String? = null

    suspend fun <R> run(key: String?, create: suspend () -> T, block: suspend (T) -> R): R {
        if (key == null || key != signature) close()
        val graph = current ?: create().also {
            current = it
            signature = key
        }
        var keep = false
        try {
            val result = block(graph)
            keep = key != null
            return result
        } finally {
            if (!keep) close()
        }
    }

    override fun close() {
        val old = current
        current = null
        signature = null
        old?.close()
    }
}
