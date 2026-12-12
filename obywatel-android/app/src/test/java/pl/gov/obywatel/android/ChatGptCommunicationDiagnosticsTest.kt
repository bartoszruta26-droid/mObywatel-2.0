// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ChatGptCommunicationDiagnosticsTest {
    @Test fun appLaunchOutcomeIsLocalDispatchNotRemoteReceipt() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        assertTrue(observeChatGptAppLaunch(log) { true })
        assertFalse(observeChatGptAppLaunch(log) { false })
        val events = log.state.value.events
        assertEquals(listOf(DiagnosticOutcome.START, DiagnosticOutcome.OK,
            DiagnosticOutcome.START, DiagnosticOutcome.ERROR), events.map { it.outcome })
        assertTrue(events.all { it.component == DiagnosticComponent.CHATGPT &&
            it.protocol == DiagnosticProtocol.LOCAL && it.stage == DiagnosticStage.APP_LAUNCH })
        assertEquals(DiagnosticError.SERVICE_UNAVAILABLE, events.last().error)
    }

    @Test fun handoffDiagnosticsDoNotExposePayloadOrPretendToVerifySender() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val privateText = "synthetic-secret-request-id-and-answer"
        assertEquals(privateText, observeHandoffStage(DiagnosticStage.REPLY_VALIDATION, log) { privateText })
        val failure = IllegalArgumentException(privateText)
        assertSame(failure, runCatching {
            observeHandoffStage(DiagnosticStage.REPLY_VALIDATION, log) { throw failure }
        }.exceptionOrNull())
        recordHandoffEnded(log)
        val events = log.state.value.events
        assertEquals(DiagnosticError.PROTOCOL, events[3].error)
        assertEquals(DiagnosticOutcome.CANCELLED, events.last().outcome)
        assertFalse(log.report().contains(privateText))
        assertTrue(events.all { it.component == DiagnosticComponent.CHATGPT && it.protocol == DiagnosticProtocol.LOCAL })
    }

    @Test fun offDisablesAllChatGptDiagnosticsWithoutChangingResult() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.OFF) }
        assertTrue(observeChatGptAppLaunch(log) { true })
        recordHandoffEnded(log)
        assertTrue(log.state.value.events.isEmpty())
    }
    @Test fun completedLocalExchangeEndsWithoutClaimingRemoteExecution() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.DEBUG) }
        recordHandoffEnded(log, replyAccepted = true)
        val event = log.state.value.events.single()
        assertEquals(DiagnosticStage.HANDOFF_END, event.stage)
        assertEquals(DiagnosticOutcome.OK, event.outcome)
        assertEquals(DiagnosticProtocol.LOCAL, event.protocol)
    }
}
