// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

internal fun boundedGenreScore(matches: Sequence<*>, weight: Int): Int {
    require(weight in 1..20)
    val needed = (20 + weight - 1) / weight
    return (matches.take(needed).count() * weight).coerceAtMost(20)
}
