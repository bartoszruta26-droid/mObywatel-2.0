// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal const val GGUF_CONTEXT = "gguf_context_v2"
internal const val GGUF_TRY = "gguf_try_v2"
internal val contextSizes = listOf(0, 1024, 2048, 4096, 8192, 16384, 32768)

internal fun ggufWindow(manual: Int, automatic: Int, cap: Int, attempt: Boolean,
                        low: Boolean, thermal: Int?): Int {
    val wanted = manual.takeIf { it in contextSizes && it > 0 } ?: automatic.coerceIn(1024, 32768)
    if (low || (thermal ?: 0) >= 3) return 1024
    return if (attempt) wanted else minOf(wanted, cap)
}

internal fun QwenPack.admissionBytes(paged: Boolean, attempt: Boolean): Long =
    if (paged && attempt) reserveBytes else ramBudget(paged)
