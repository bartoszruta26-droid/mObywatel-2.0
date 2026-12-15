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

    /** Preserve the stored preference; reduce only the budget of a new request. */
    fun effectiveThreads(preferred: Int, processors: Int, powerSaving: Boolean): Int =
        threads(preferred, processors).let { if (powerSaving) minOf(it, 2) else it }
}

/** Fixed local budgets. Persist stable names, not enum ordinals. */
internal enum class LocalReplyProfile(val contextTokens: Int, val outputTokens: Int) {
    SHORT(1024, 64),
    STANDARD(2048, 128),
    EXTENDED(2048, 256);

    companion object {
        fun fromStored(value: String?): LocalReplyProfile =
            entries.firstOrNull { it.name == value } ?: STANDARD
    }
}
