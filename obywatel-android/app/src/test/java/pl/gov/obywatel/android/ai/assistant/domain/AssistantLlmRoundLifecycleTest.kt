// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantLlmRoundLifecycleTest {
    private fun assertSequence(
        kinds: List<AssistantLlmEventKind>,
        expected: List<Boolean>
    ) {
        val gate = AssistantLlmRoundLifecycle()
        assertEquals(expected, kinds.map(gate::accepts))
    }

    @Test
    fun acceptsOrdinaryTextRound() = assertSequence(
        listOf(AssistantLlmEventKind.STARTED, AssistantLlmEventKind.TEXT_DELTA,
            AssistantLlmEventKind.USAGE, AssistantLlmEventKind.COMPLETED),
        listOf(true, true, true, true)
    )

    @Test
    fun acceptsToolRound() = assertSequence(
        listOf(AssistantLlmEventKind.STARTED, AssistantLlmEventKind.TEXT_DELTA,
            AssistantLlmEventKind.TOOL_PROPOSAL, AssistantLlmEventKind.USAGE,
            AssistantLlmEventKind.COMPLETED),
        listOf(true, true, true, true, true)
    )

    @Test
    fun allowsStartupFailureWithoutStarted() = assertSequence(
        listOf(AssistantLlmEventKind.FAILED),
        listOf(true)
    )

    @Test
    fun rejectsContentAndCompletionBeforeStart() {
        for (kind in listOf(AssistantLlmEventKind.TEXT_DELTA,
            AssistantLlmEventKind.TOOL_PROPOSAL, AssistantLlmEventKind.USAGE,
            AssistantLlmEventKind.COMPLETED)) {
            assertSequence(listOf(kind), listOf(false))
        }
    }

    @Test
    fun rejectsSecondStartInSameRound() = assertSequence(
        listOf(AssistantLlmEventKind.STARTED, AssistantLlmEventKind.STARTED),
        listOf(true, false)
    )

    @Test
    fun rejectsRepeatedUsageInSameRound() = assertSequence(
        listOf(AssistantLlmEventKind.STARTED, AssistantLlmEventKind.USAGE,
            AssistantLlmEventKind.USAGE),
        listOf(true, true, false)
    )

    @Test
    fun rejectsNewTextAfterUsage() = assertSequence(
        listOf(AssistantLlmEventKind.STARTED, AssistantLlmEventKind.TEXT_DELTA,
            AssistantLlmEventKind.USAGE, AssistantLlmEventKind.TEXT_DELTA),
        listOf(true, true, true, false)
    )

    @Test
    fun rejectsNewToolProposalAfterUsage() = assertSequence(
        listOf(AssistantLlmEventKind.STARTED, AssistantLlmEventKind.TOOL_PROPOSAL,
            AssistantLlmEventKind.USAGE, AssistantLlmEventKind.TOOL_PROPOSAL),
        listOf(true, true, true, false)
    )

    @Test
    fun rejectsEventsAfterCompletion() = assertSequence(
        listOf(AssistantLlmEventKind.STARTED, AssistantLlmEventKind.COMPLETED,
            AssistantLlmEventKind.TEXT_DELTA, AssistantLlmEventKind.FAILED),
        listOf(true, true, false, false)
    )

    @Test
    fun rejectsEventsAfterStartupFailure() = assertSequence(
        listOf(AssistantLlmEventKind.FAILED, AssistantLlmEventKind.COMPLETED),
        listOf(true, false)
    )
}
