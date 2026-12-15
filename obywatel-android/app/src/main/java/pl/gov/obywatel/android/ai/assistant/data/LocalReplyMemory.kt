// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import android.os.Debug

/** Process-wide heap samples, not model-specific RAM, PSS or peak memory. */
internal data class LocalReplyMemory(val managedUsedBytes: Long, val nativeAllocatedBytes: Long?) {
    init {
        require(managedUsedBytes >= 0)
        require(nativeAllocatedBytes == null || nativeAllocatedBytes >= 0)
    }

    fun managedDeltaFrom(before: LocalReplyMemory): Long =
        managedUsedBytes - before.managedUsedBytes

    fun nativeDeltaFrom(before: LocalReplyMemory): Long? {
        val prior = before.nativeAllocatedBytes ?: return null
        return nativeAllocatedBytes?.minus(prior)
    }

    companion object {
        internal fun fromSamples(total: Long, free: Long, native: Long?): LocalReplyMemory? {
            if (total < 0 || free < 0 || free > total) return null
            return LocalReplyMemory(total - free, native?.takeIf { it >= 0 })
        }

        fun sample(): LocalReplyMemory? {
            val runtime = Runtime.getRuntime()
            val total = runtime.totalMemory()
            val free = runtime.freeMemory()
            if (total < 0 || free < 0 || free > total) return null
            val native = try { Debug.getNativeHeapAllocatedSize().takeIf { it >= 0 } }
                catch (_: RuntimeException) { null }
                catch (_: LinkageError) { null }
            return fromSamples(total, free, native)
        }
    }
}
