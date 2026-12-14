// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

/** Conservative local CPU budget. This does not claim measured thermal or RAM safety. */
internal object LocalInferenceResources {
    const val DEFAULT_THREADS = 2
    const val MAX_THREADS = 4

    fun maximum(processors: Int): Int = processors.coerceIn(1, MAX_THREADS)

    fun threads(preferred: Int, processors: Int = Runtime.getRuntime().availableProcessors()): Int =
        preferred.coerceIn(1, maximum(processors))
}
