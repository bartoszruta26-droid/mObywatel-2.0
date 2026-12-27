// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import pl.gov.obywatel.android.ai.tts.domain.*

internal data class ReadingPhrase(val text: String, val rate: Float, val pitch: Float, val gapMs: Long)

internal fun readingPhrases(
    text: String, plan: TtsProsodyPlan?, rate: Float, pitch: Float, limit: Int
): List<ReadingPhrase> {
    val result = mutableListOf<ReadingPhrase>()
    fun append(source: String, speed: Float, tone: Float, pause: Int) {
        val chunks = TtsTextSegmenter.segment(source, limit)
        chunks.forEachIndexed { index, chunk ->
            // The engine already voices punctuation. Add only a short breathing space.
            val gap = when {
                index != chunks.lastIndex -> 0L
                pause >= 600 -> 260L
                pause >= 360 -> 105L
                pause >= 320 -> 60L
                else -> 0L
            }
            result.add(ReadingPhrase(chunk.text, (rate * speed).coerceIn(0.65f,1.6f),
                (pitch * tone).coerceIn(0.8f,1.2f), gap))
        }
    }
    val parts = plan?.segments.orEmpty()
    if (parts.isEmpty()) append(text,1f,1f,0)
    else {
        require(plan?.normalizedTextLengthUtf16 == text.length)
        var start = 0
        var speed = 1f
        for ((i, part) in parts.withIndex()) {
            require(text.regionMatches(part.outputStartUtf16,part.text,0,part.text.length))
            // Keep comma-separated clauses together so the voice retains sentence intonation.
            speed = minOf(speed, part.rate.multiplier)
            if (part.pauseAfterMs < 320 && i != parts.lastIndex) continue
            val end = if (i == parts.lastIndex) text.length else part.outputEndUtf16
            val tone = when (part.style) {
                TtsProsodyStyle.QUESTION_RISING -> 1.025f
                TtsProsodyStyle.CALM -> 0.99f
                else -> 1f
            }
            append(text.substring(start,end), if (speed < 1f) 0.93f else 1f, tone, part.pauseAfterMs)
            start = end
            speed = 1f
        }
    }
    return result
}
