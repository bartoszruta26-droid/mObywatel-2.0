// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import pl.gov.obywatel.android.*

/** An explicit local JNI session check, not a model load or inference test.
 * Invoke from an IO dispatcher. No file path, prompt, network or tool input. */
internal enum class LlamaBackendCheckResult {
    SESSION_CREATED_AND_CLOSED, LIBRARY_UNAVAILABLE, RESOURCE_EXHAUSTED, CHECK_FAILED, BUSY
}

internal object LlamaBackendCheck {
    /** Share admission with model generation and artifact preflight. */
    suspend fun checkAdmitted(
        admission: LocalInferenceAdmission = LocalInferenceAdmission.shared,
        diagnosticLog: DiagnosticBuffer = AppDiagnostics.log,
        bridgeFactory: () -> LlamaBridge = { LlamaJniBridge }
    ): LlamaBackendCheckResult = admission.runOrBusy(onBusy = { LlamaBackendCheckResult.BUSY }) {
        val operation = DiagnosticOperationIds.next()
        val startedAt = System.nanoTime()
        fun record(level: DiagnosticLevel, outcome: DiagnosticOutcome, error: DiagnosticError? = null) {
            diagnosticLog.record(level, DiagnosticComponent.AI, DiagnosticProtocol.LOCAL,
                DiagnosticStage.SERVICE_CHECK, outcome, error = error, operationId = operation,
                elapsedMillis = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0))
        }
        record(DiagnosticLevel.VERBOSE, DiagnosticOutcome.START)
        val result = try {
            withContext(Dispatchers.IO) { check(bridgeFactory) }.also {
                currentCoroutineContext().ensureActive()
            }
        } catch (cancelled: CancellationException) {
            record(DiagnosticLevel.DEBUG, DiagnosticOutcome.CANCELLED)
            throw cancelled
        }
        when (result) {
            LlamaBackendCheckResult.SESSION_CREATED_AND_CLOSED -> record(DiagnosticLevel.DEBUG, DiagnosticOutcome.OK)
            LlamaBackendCheckResult.LIBRARY_UNAVAILABLE -> record(DiagnosticLevel.ERROR, DiagnosticOutcome.ERROR, DiagnosticError.SERVICE_UNAVAILABLE)
            else -> record(DiagnosticLevel.ERROR, DiagnosticOutcome.ERROR, DiagnosticError.OTHER)
        }
        result
    }

    fun check(bridgeFactory: () -> LlamaBridge = { LlamaJniBridge }): LlamaBackendCheckResult {
        return try {
            val bridge = bridgeFactory()
            val handle = bridge.create(contextTokens = 128, threads = 1)
            if (handle <= 0L) LlamaBackendCheckResult.CHECK_FAILED
            else {
                bridge.close(handle)
                LlamaBackendCheckResult.SESSION_CREATED_AND_CLOSED
            }
        } catch (_: LinkageError) {
            LlamaBackendCheckResult.LIBRARY_UNAVAILABLE
        } catch (_: OutOfMemoryError) {
            LlamaBackendCheckResult.RESOURCE_EXHAUSTED
        } catch (cancelled: java.util.concurrent.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            LlamaBackendCheckResult.CHECK_FAILED
        }
    }
}
