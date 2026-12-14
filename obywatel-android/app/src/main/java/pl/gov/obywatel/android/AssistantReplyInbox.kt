// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory, single pending handoff. Imported replies are text, not instructions. */
internal class AssistantReplySession {
    internal class State(val requestId: String, val answer: String? = null) {
        override fun toString() = "AssistantReplySession.State(redacted)"
    }

    private val current = MutableStateFlow<State?>(null)
    val state = current.asStateFlow()

    @Synchronized fun begin(requestId: String): Boolean {
        if (current.value != null) return false
        require(Regex("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}").matches(requestId))
        current.value = State(requestId)
        return true
    }

    @Synchronized fun preview(bytes: ByteArray): State? {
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
    val session = AssistantReplySession()
}
