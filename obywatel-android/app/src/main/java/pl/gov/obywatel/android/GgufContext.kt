// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal const val GGUF_CONTEXT = "gguf_context_v2"
internal const val GGUF_TRY = "gguf_try_v2"
internal val contextSizes = listOf(0, 1024, 2048, 4096, 8192, 16384, 32768)

internal const val LEGAL_CONTEXT_ENABLED = "legal_context_enabled_v1"

// The performance preset controls batching and KV precision only.
internal fun ggufWindow(manual: Int, profileTokens: Int): Int =
    manual.takeIf { it > 0 && it in contextSizes } ?: profileTokens

internal fun QwenPack.admissionBytes(paged: Boolean, attempt: Boolean): Long =
    if (paged && attempt) reserveBytes else ramBudget(paged)
