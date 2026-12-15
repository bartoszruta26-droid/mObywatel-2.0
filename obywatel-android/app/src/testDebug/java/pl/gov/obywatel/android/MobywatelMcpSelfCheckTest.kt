// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MobywatelMcpSelfCheckTest {
    private fun check(raw: String) = MobywatelMcpSelfCheck.verifyPing(raw.toByteArray(Charsets.UTF_8))

    @Test fun acceptsOnlyCorrelatedEmptyPingResult() {
        assertTrue(check("""{"jsonrpc":"2.0","id":1,"result":{}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":2,"result":{}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":"1","result":{}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":1,"result":{"extra":true}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":1,"error":{"code":-32600,"message":"fixture"}}"""))
    }

    @Test fun rejectsMalformedOrOversizedResponses() {
        assertFalse(check("""{"jsonrpc":"2.0","id":1,"id":1,"result":{}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":1,"result":{},"extra":true}"""))
        assertFalse(check("not JSON"))
        assertFalse(MobywatelMcpSelfCheck.verifyPing(ByteArray(8193)))
    }

    @Test fun successfulLocalCheckRecordsCorrelatedRedactedEvents() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        assertTrue(MobywatelMcpSelfCheck.observeLocalCheck(log) { true })
        val events = log.state.value.events
        assertEquals(listOf(DiagnosticLevel.VERBOSE, DiagnosticLevel.DEBUG), events.map { it.level })
        assertEquals(listOf(DiagnosticOutcome.START, DiagnosticOutcome.OK), events.map { it.outcome })
        assertNotNull(events.first().operationId)
        assertEquals(events.first().operationId, events.last().operationId)
        assertEquals(listOf(events.last()), log.state.value.notificationEvents)
    }

    @Test fun unsuccessfulLocalCheckReportsErrorWithoutExceptionText() {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        assertFalse(MobywatelMcpSelfCheck.observeLocalCheck(log) { error("Private test fixture") })
        assertEquals(DiagnosticLevel.ERROR, log.state.value.events.last().level)
        assertEquals(DiagnosticOutcome.ERROR, log.state.value.events.last().outcome)
        assertFalse(log.report().contains("Private test fixture"))
    }
}
