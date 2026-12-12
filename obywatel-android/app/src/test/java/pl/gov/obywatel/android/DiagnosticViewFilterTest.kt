// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class DiagnosticViewFilterTest {
    @Test fun viewFilterDoesNotChangeHistoryOrRecordingLevel() {
        val log = DiagnosticBuffer()
        log.setLevel(DiagnosticLevel.VERBOSE)
        log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.APP, DiagnosticProtocol.NONE,
            DiagnosticStage.APPLICATION, DiagnosticOutcome.OK)
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS,
            DiagnosticStage.CONNECT_AND_AUTH, DiagnosticOutcome.ERROR, error = DiagnosticError.AUTHENTICATION)
        log.record(DiagnosticLevel.VERBOSE, DiagnosticComponent.MAIL, DiagnosticProtocol.SMTP_TLS,
            DiagnosticStage.CONNECT_AND_AUTH, DiagnosticOutcome.START)
        val before = log.state.value
        val filtered = filterDiagnosticEvents(before.events, DiagnosticComponent.MAIL, DiagnosticLevel.ERROR)
        assertEquals(1, filtered.size)
        assertEquals(DiagnosticError.AUTHENTICATION, filtered.single().error)
        assertEquals(3, filterDiagnosticEvents(before.events).size)
        assertEquals(2, filterDiagnosticEvents(before.events, DiagnosticComponent.MAIL).size)
        assertTrue(filterDiagnosticEvents(before.events, DiagnosticComponent.APP, DiagnosticLevel.ERROR).isEmpty())
        assertEquals(before, log.state.value)
        assertEquals(filtered.single().reportLine(), diagnosticReport(filtered))
        assertEquals("", diagnosticReport(emptyList()))
    }
    @Test fun outcomeFilterCombinesWithComponentAndSeverity() {
        val log = DiagnosticBuffer()
        log.setLevel(DiagnosticLevel.VERBOSE)
        log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS,
            DiagnosticStage.CONNECT_AND_AUTH, DiagnosticOutcome.CANCELLED)
        log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS,
            DiagnosticStage.CONNECT_AND_AUTH, DiagnosticOutcome.OK)
        log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.NEXTCLOUD, DiagnosticProtocol.HTTPS,
            DiagnosticStage.HTTP_REQUEST, DiagnosticOutcome.CANCELLED)
        val before = log.state.value
        val filtered = filterDiagnosticEvents(before.events, DiagnosticComponent.MAIL,
            DiagnosticLevel.DEBUG, outcome = DiagnosticOutcome.CANCELLED)
        assertEquals(listOf(before.events.first()), filtered)
        assertEquals(2, filterDiagnosticEvents(before.events, outcome = DiagnosticOutcome.CANCELLED).size)
        assertEquals(before.events, filterDiagnosticEvents(before.events, outcome = null))
        assertEquals(before, log.state.value)
    }
}
