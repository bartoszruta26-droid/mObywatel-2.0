// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import pl.gov.obywatel.android.*

class LocalInferenceAdmissionTest {
    @Test fun concurrentRequestIsRejectedWithoutRunningItsBlock() = runBlocking {
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        val gate = LocalInferenceAdmission(log)
        val entered = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val first = async {
            gate.runOrBusy({ "busy" }) {
                entered.complete(Unit)
                finish.await()
                "done"
            }
        }
        try {
            entered.await()
            assertEquals("busy", gate.runOrBusy({ "busy" }) { error("Must not run") })
            assertEquals(DiagnosticError.CONFLICT, log.state.value.events.last().error)
        } finally {
            finish.complete(Unit)
        }
        assertEquals("done", first.await())
        assertEquals("next", gate.runOrBusy({ "busy" }) { "next" })
    }

    @Test fun cancellationReleasesAdmissionAfterCleanup() = runBlocking {
        val gate = LocalInferenceAdmission()
        val entered = CompletableDeferred<Unit>()
        val cleaning = CompletableDeferred<Unit>()
        val cleanupDone = CompletableDeferred<Unit>()
        val job = launch {
            gate.runOrBusy({ error("Unexpected busy") }) {
                try {
                    entered.complete(Unit)
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) {
                        cleaning.complete(Unit)
                        cleanupDone.await()
                    }
                }
            }
        }
        entered.await()
        job.cancel()
        try {
            cleaning.await()
            assertEquals("busy", gate.runOrBusy({ "busy" }) { error("Cleanup still active") })
        } finally {
            cleanupDone.complete(Unit)
        }
        job.join()
        assertEquals("ready", gate.runOrBusy({ "busy" }) { "ready" })
    }

    @Test fun exceptionsDoNotLeaveAdmissionLocked() = runBlocking {
        try {
            gateFixture.runOrBusy({ Unit }) { throw IllegalStateException("fixture") }
            fail("Expected exception")
        } catch (_: IllegalStateException) {
            assertEquals("ready", gateFixture.runOrBusy({ "busy" }) { "ready" })
        }
        Unit
    }

    private val gateFixture = LocalInferenceAdmission()
}
