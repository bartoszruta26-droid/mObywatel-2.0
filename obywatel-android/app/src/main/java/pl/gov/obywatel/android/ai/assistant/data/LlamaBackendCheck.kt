// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

/** An explicit local JNI session check, not a model load or inference test.
 * Invoke from an IO dispatcher. No file path, prompt, network or tool input. */
internal enum class LlamaBackendCheckResult {
    SESSION_CREATED_AND_CLOSED, LIBRARY_UNAVAILABLE, RESOURCE_EXHAUSTED, CHECK_FAILED
}

internal object LlamaBackendCheck {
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
