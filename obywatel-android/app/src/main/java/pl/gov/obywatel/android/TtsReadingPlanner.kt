// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal object TtsReadingPlanner {
    val modes = linkedMapOf("AUTO" to "Automatyczny", "ONE" to "Jedno zdanie",
        "THREE" to "Trzy zdania", "PARA" to "Cały akapit")

    fun group(parts: List<String>, style: ReaderStyle, limit: Int): List<String> {
        if (style.cast.isNotEmpty() || style.dialogue >= 0 || limit > 224 || parts.size < 2) return parts
        val count = when (style.readMode) {
            "ONE" -> 1
            "THREE" -> 3
            "PARA" -> Int.MAX_VALUE
            else -> if (style.lastRtf <= .8f) 3 else if (style.lastRtf <= 1f) 2 else 1
        }
        val cap = if (style.readMode == "AUTO")
            (style.bufferSec * 24 * style.rate).toInt().coerceIn(48,limit) else limit
        val result = mutableListOf<String>()
        var current = ""
        var size = 0
        for (next in parts) {
            val abbreviated = current.substringAfterLast(' ').lowercase() in
                setOf("dr.", "prof.", "mgr.", "np.", "itd.", "ul.", "św.", "inż.", "im.", "godz.")
            if (current.isNotEmpty() && ((!abbreviated && size >= count) ||
                    current.length + next.length + 1 > cap || ReaderScript.pauseMs(current)>0 ||
                    next.startsWith("—") || next.startsWith("– "))) {
                result.add(current)
                current = ""
                size = 0
            }
            current = if (current.isEmpty()) next else "$current $next"
            size++
        }
        if (current.isNotEmpty()) result.add(current)
        return result
    }
}
