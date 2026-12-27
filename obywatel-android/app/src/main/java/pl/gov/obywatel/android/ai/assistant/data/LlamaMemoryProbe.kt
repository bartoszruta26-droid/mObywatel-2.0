// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

/** Checkpoints, not a continuous peak-memory measurement. */
internal enum class LlamaMemoryPhase {
    BEFORE_NATIVE_ALLOCATION, AFTER_MODEL_LOAD, AFTER_PROMPT, AFTER_GENERATION, AFTER_RELEASE
}

/** No model path, identifiers, conversation text or credentials are recorded. */
internal data class LlamaMemorySample(
    val phase: LlamaMemoryPhase,
    val contextTokens: Int,
    val processPssBytes: Long
)

/** Optional, synchronous local instrumentation. The source returns process PSS in KiB
 * (e.g. Android Debug.getPss), not device-wide used RAM. Invalid/unavailable readings
 * are omitted; non-fatal probe exceptions do not change inference results.
 * The callbacks must be quick and must not perform network or persistent writes.
 */
internal class LlamaMemoryProbe(
    private val readProcessPssKiB: () -> Long,
    private val publish: (LlamaMemorySample) -> Unit
) {
    fun capture(phase: LlamaMemoryPhase, contextTokens: Int) {
        if (contextTokens !in 128..40960) return
        try {
            val kib = readProcessPssKiB()
            if (kib <= 0 || kib > Long.MAX_VALUE / 1024) return
            publish(LlamaMemorySample(phase, contextTokens, kib * 1024))
        } catch (_: Exception) {
            // Optional instrumentation is not an inference dependency.
        }
    }
}
