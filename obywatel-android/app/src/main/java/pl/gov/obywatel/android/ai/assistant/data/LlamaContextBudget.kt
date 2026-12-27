// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

/** Pure planning arithmetic. Inputs must be measured or conservatively estimated
 * for the actual model and runtime; artifact size alone is not a RAM estimate.
 * This planner does not allocate memory or guarantee that native loading succeeds.
 */
internal object LlamaContextBudget {
    sealed interface Decision {
        data class Ready(val contextTokens: Int) : Decision
        object InsufficientMemory : Decision
    }

    fun plan(
        requestedContextTokens: Int,
        minimumContextTokens: Int,
        outputTokens: Int,
        availableBytes: Long,
        systemReserveBytes: Long,
        fixedWorkingSetBytes: Long,
        bytesPerContextToken: Long,
        minimumInputTokens: Int = 1
    ): Decision {
        require(requestedContextTokens in 128..40960)
        require(minimumContextTokens in 128..requestedContextTokens)
        require(outputTokens in 1 until requestedContextTokens)
        require(minimumInputTokens in 1..(requestedContextTokens - outputTokens))
        require(availableBytes >= 0 && systemReserveBytes >= 0 && fixedWorkingSetBytes >= 0)
        require(bytesPerContextToken > 0)

        // Subtract only after checking each term; never multiply token counts
        // by untrusted estimates or add potentially overflowing byte counts.
        if (systemReserveBytes > availableBytes) return Decision.InsufficientMemory
        val afterReserve = availableBytes - systemReserveBytes
        if (fixedWorkingSetBytes > afterReserve) return Decision.InsufficientMemory
        val affordableTokens = (afterReserve - fixedWorkingSetBytes) / bytesPerContextToken
        val requiredTokens = maxOf(minimumContextTokens, outputTokens + minimumInputTokens)
        if (affordableTokens < requiredTokens.toLong()) return Decision.InsufficientMemory
        return Decision.Ready(minOf(requestedContextTokens.toLong(), affordableTokens).toInt())
    }
}
