// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

/** Per-round lifecycle of a provider stream; a pre-start failure is valid. */
internal enum class AssistantLlmEventKind {
    STARTED, TEXT_DELTA, TOOL_PROPOSAL, USAGE, COMPLETED, FAILED
}

/** Rejects malformed event ordering before text or tool proposals are published. */
internal class AssistantLlmRoundLifecycle {
    private var started = false
    private var usageSeen = false

    fun accepts(kind: AssistantLlmEventKind): Boolean = when (kind) {
        AssistantLlmEventKind.STARTED -> {
            if (started) false else { started = true; true }
        }
        AssistantLlmEventKind.TEXT_DELTA,
        AssistantLlmEventKind.TOOL_PROPOSAL,
        AssistantLlmEventKind.COMPLETED -> started
        AssistantLlmEventKind.USAGE -> {
            if (!started || usageSeen) false else { usageSeen = true; true }
        }
        AssistantLlmEventKind.FAILED -> true
    }
}
