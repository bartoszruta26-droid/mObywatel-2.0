// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** A presentation permutation only: OWDF2 wire bytes and repair requests are unchanged. */
internal object QrMultiSchedule {
    fun order(meta: QrFileProtocol.Metadata, selected: List<Int>? = null): List<Int> {
        val wanted = selected?.toSet() ?: (0 until meta.frameCount).toSet()
        require(wanted.isNotEmpty() && wanted.all { it in 0 until meta.frameCount })
        if (meta.count == 1) return listOf(0)
        val groups = (0 until meta.groups).map { g ->
            val start = g * (QrFileProtocol.GROUP + 2)
            val n = minOf(QrFileProtocol.GROUP, meta.count - g * QrFileProtocol.GROUP)
            val local = (0 until n).toMutableList()
            // Put the two independent parity symbols in different temporal regions.
            local.add(n / 3, n)
            local.add((2 * n / 3 + 1).coerceAtMost(local.size), n + 1)
            val shift = (g * 5) % local.size
            (local.drop(shift) + local.take(shift)).map { start + it }.filter { it in wanted }
        }
        // Spread bursts across FEC blocks rather than losing consecutive symbols of one block.
        return (0 until groups.maxOf { it.size }).flatMap { i -> groups.mapNotNull { it.getOrNull(i) } }
            .also { check(it.size == wanted.size && it.toSet() == wanted) }
    }

    /** Up to four unique symbols; two lanes use half-phase, four use quarter-phases.
     * Rotate physical quadrants after a complete sequence, not each quarter (avoids phase locking).
     */
    fun positions(order: List<Int>, tick: Int, channels: Int, rotation: Boolean): List<Int> {
        require(order.isNotEmpty() && channels in setOf(1, 2, 4) && tick >= 0)
        val n = order.size
        val lanes = minOf(channels, n)
        val phase = tick % n
        val shift = if (rotation && lanes > 1) (tick / n) % lanes else 0
        return List(lanes) { slot ->
            val lane = (slot + shift) % lanes
            order[(phase + lane * n / lanes) % n]
        }
    }

    fun idealTicks(size: Int, channels: Int): Int {
        require(size > 0 && channels in setOf(1, 2, 4))
        return (size + channels - 1) / channels
    }
}
