// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory, single pending handoff. Imported replies are text, not instructions. */
internal class AssistantReplySession(
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS
) {
    companion object {
        const val DEFAULT_TIMEOUT_MS = 60 * 60 * 1000L
    }

    init { require(timeoutMs in 1..DEFAULT_TIMEOUT_MS) }
    private var startedAtMs = 0L

    private fun expirePending() {
        val pending = current.value ?: return
        if (pending.answer != null) return
        val elapsed = nowMs() - startedAtMs
        if (elapsed < 0 || elapsed >= timeoutMs) current.value = null
    }

    /** Only an active local request may receive a reply; no restart persistence. */
    @Synchronized fun isActive(requestId: String): Boolean {
        expirePending()
        return current.value?.requestId == requestId
    }
    internal class State(val requestId: String, val answer: String? = null) {
        override fun toString() = "AssistantReplySession.State(redacted)"
    }

    private val current = MutableStateFlow<State?>(null)
    val state = current.asStateFlow()

    @Synchronized fun begin(requestId: String): Boolean {
        expirePending()
        if (current.value != null) return false
        require(Regex("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}").matches(requestId))
        startedAtMs = nowMs()
        current.value = State(requestId)
        return true
    }

    @Synchronized fun preview(bytes: ByteArray): State? {
        expirePending()
        val pending = current.value ?: return null
        if (pending.answer != null) return null
        val answer = runCatching { AssistantHandoffCodec.reply(bytes, pending.requestId) }.getOrNull()
            ?: return null
        return State(pending.requestId, answer)
    }

    /** Called only by an explicit local user action; revalidate against current state. */
    @Synchronized fun accept(bytes: ByteArray, expectedId: String): Boolean {
        val candidate = preview(bytes) ?: return false
        if (candidate.requestId != expectedId) return false
        current.value = candidate
        return true
    }

    @Synchronized fun end(requestId: String) {
        if (current.value?.requestId == requestId) current.value = null
    }
}

internal object AssistantReplyInbox {
    val session = AssistantReplySession(nowMs = SystemClock::elapsedRealtime)
}
