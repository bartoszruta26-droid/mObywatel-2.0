// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking
import pl.gov.obywatel.android.DiagnosticBuffer
import pl.gov.obywatel.android.DiagnosticLevel
import pl.gov.obywatel.android.DiagnosticOutcome

class LlamaBackendCheckTest {
    private class Bridge(private val handle: Long = 7L) : LlamaBridge {
        var created = 0
        var closed = 0
        override fun create(contextTokens: Int, threads: Int): Long {
            assertEquals(128, contextTokens)
            assertEquals(1, threads)
            created++
            return handle
        }
        override fun close(handle: Long) {
            assertEquals(this.handle, handle)
            closed++
        }
        override fun load(handle: Long, path: ByteArray) = error("No model load expected")
        override fun prepare(handle: Long, roles: Array<String>, contents: Array<ByteArray>,
            maxOutputTokens: Int, temperature: Float, topP: Float): Int = error("No prompt expected")
        override fun next(handle: Long): ByteArray? = error("No generation expected")
        override fun cancel(handle: Long) = error("No cancellation expected")
    }

    @Test fun successfulCheckCreatesAndClosesExactlyOneSession() {
        val bridge = Bridge()
        assertEquals(LlamaBackendCheckResult.SESSION_CREATED_AND_CLOSED, LlamaBackendCheck.check { bridge })
        assertEquals(1, bridge.created)
        assertEquals(1, bridge.closed)
    }

    @Test fun invalidHandleDoesNotReportSuccess() {
        val bridge = Bridge(0)
        assertEquals(LlamaBackendCheckResult.CHECK_FAILED, LlamaBackendCheck.check { bridge })
        assertEquals(0, bridge.closed)
    }

    @Test fun unavailableLibraryAndMemoryAreDistinct() {
        assertEquals(LlamaBackendCheckResult.LIBRARY_UNAVAILABLE, LlamaBackendCheck.check { throw UnsatisfiedLinkError() })
        assertEquals(LlamaBackendCheckResult.RESOURCE_EXHAUSTED, LlamaBackendCheck.check { throw OutOfMemoryError() })
        assertEquals(LlamaBackendCheckResult.CHECK_FAILED, LlamaBackendCheck.check { error("test") })
    }

    @Test fun cancellationIsNotConvertedIntoAnOrdinaryFailure() {
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            LlamaBackendCheck.check { throw java.util.concurrent.CancellationException() }
        }
    }

    @Test fun busyAdmissionPreventsNativeSessionCreation() = runBlocking {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val gate = LocalInferenceAdmission(log)
        val bridge = Bridge()
        val result = gate.runOrBusy({ error("Unexpected busy") }) {
            LlamaBackendCheck.checkAdmitted(gate, log) { bridge }
        }
        assertEquals(LlamaBackendCheckResult.BUSY, result)
        assertEquals(0, bridge.created)
        assertEquals(0, bridge.closed)
    }

    @Test fun admittedCheckRecordsCompletionAndClosesSession() = runBlocking {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val bridge = Bridge()
        assertEquals(LlamaBackendCheckResult.SESSION_CREATED_AND_CLOSED,
            LlamaBackendCheck.checkAdmitted(LocalInferenceAdmission(log), log) { bridge })
        assertEquals(1, bridge.created)
        assertEquals(1, bridge.closed)
        val events = log.state.value.events
        assertEquals(listOf(DiagnosticLevel.VERBOSE, DiagnosticLevel.DEBUG), events.map { it.level })
        assertEquals(listOf(DiagnosticOutcome.START, DiagnosticOutcome.OK), events.map { it.outcome })
        assertNotNull(events.first().operationId)
        assertEquals(events.first().operationId, events.last().operationId)
        assertTrue(events.all { (it.elapsedMillis ?: -1) >= 0 })
        assertEquals(listOf(events.last()), log.state.value.notificationEvents)
    }

    @Test fun admittedFailureReleasesGateForAnotherCheck() = runBlocking {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val gate = LocalInferenceAdmission(log)
        assertEquals(LlamaBackendCheckResult.LIBRARY_UNAVAILABLE,
            LlamaBackendCheck.checkAdmitted(gate, log) { throw UnsatisfiedLinkError("fixture") })
        assertEquals(DiagnosticOutcome.ERROR, log.state.value.events.last().outcome)
        assertFalse(log.report().contains("fixture"))
        assertEquals(LlamaBackendCheckResult.SESSION_CREATED_AND_CLOSED,
            LlamaBackendCheck.checkAdmitted(gate, log) { Bridge() })
    }
}
