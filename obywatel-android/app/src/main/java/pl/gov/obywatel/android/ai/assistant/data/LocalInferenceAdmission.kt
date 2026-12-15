// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import pl.gov.obywatel.android.*

/** Non-queuing admission for local conversation and synthetic diagnostic requests.
 * Ownership extends through provider release. This is not a device-wide RAM reservation. */
internal class LocalInferenceAdmission(private val log: DiagnosticBuffer = AppDiagnostics.log) {
    private val gate = Mutex()

    suspend fun <T> runOrBusy(onBusy: () -> T, block: suspend () -> T): T {
        currentCoroutineContext().ensureActive()
        if (!gate.tryLock()) {
            log.record(DiagnosticLevel.ERROR, DiagnosticComponent.AI, DiagnosticProtocol.LOCAL,
                DiagnosticStage.LLM_ADMISSION, DiagnosticOutcome.ERROR, error = DiagnosticError.CONFLICT)
            return onBusy()
        }
        try {
            currentCoroutineContext().ensureActive()
            return block()
        } finally {
            gate.unlock()
        }
    }

    companion object {
        val shared = LocalInferenceAdmission()
    }
}
