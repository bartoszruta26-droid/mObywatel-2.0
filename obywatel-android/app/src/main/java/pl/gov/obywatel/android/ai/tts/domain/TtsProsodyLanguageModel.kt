// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

/**
 * Typed request for a local Polish language model. It receives already-normalized
 * clauses and may return only prosody controls; it cannot rewrite the document.
 */
data class TtsProsodyModelRequest(
    val profile: TtsProsodyProfile,
    val segments: List<TtsProsodyModelInputSegment>
) {
    init {
        require(segments.size <= MAX_SEGMENTS)
        segments.forEachIndexed { index, segment -> require(segment.index == index) }
    }

    companion object {
        const val MAX_SEGMENTS = 512

        fun fromPlan(
            plan: TtsProsodyPlan,
            profile: TtsProsodyProfile
        ): TtsProsodyModelRequest = TtsProsodyModelRequest(
            profile = profile,
            segments = plan.segments.map { segment ->
                TtsProsodyModelInputSegment(
                    index = segment.index,
                    text = segment.text,
                    outputStartUtf16 = segment.outputStartUtf16,
                    rate = segment.rate,
                    pitchRange = segment.pitchRange,
                    style = segment.style,
                    pauseAfterMs = segment.pauseAfterMs,
                    protected = segment.rate == TtsSpeechRate.SLOW ||
                        segment.style == TtsProsodyStyle.ENUNCIATED
                )
            }
        )
    }
}

data class TtsProsodyModelInputSegment(
    val index: Int,
    val text: String,
    val outputStartUtf16: Int,
    val rate: TtsSpeechRate,
    val pitchRange: TtsPitchRange,
    val style: TtsProsodyStyle,
    val pauseAfterMs: Int,
    val protected: Boolean
) {
    init {
        require(index >= 0)
        require(text.isNotBlank())
        require(outputStartUtf16 >= 0)
        require(pauseAfterMs in 0..1_500)
    }
}

/** Model offsets are relative to expectedText, never to the source document. */
data class TtsProsodyModelEmphasis(
    val startUtf16: Int,
    val endUtf16: Int
) {
    init {
        require(startUtf16 >= 0 && endUtf16 > startUtf16)
    }
}

data class TtsProsodyModelHint(
    val segmentIndex: Int,
    val expectedText: String,
    val rate: TtsSpeechRate? = null,
    val pitchRange: TtsPitchRange? = null,
    val style: TtsProsodyStyle? = null,
    val pauseAfterMs: Int? = null,
    val emphasis: List<TtsProsodyModelEmphasis> = emptyList()
) {
    init {
        require(segmentIndex >= 0)
        require(expectedText.isNotBlank())
        require(pauseAfterMs == null || pauseAfterMs in 0..1_500)
        require(emphasis.size <= 32)
    }
}

/**
 * Implement with the on-device Polish LLM. Implementations must not send text
 * to a remote service. The response is untrusted and must pass the validator.
 */
interface TtsProsodyLanguageModel {
    suspend fun suggest(request: TtsProsodyModelRequest): List<TtsProsodyModelHint>
}

/**
 * Applies only bounded, typed controls. The model cannot change or reorder text,
 * split/merge clauses, change source mappings, or accelerate protected warnings.
 */
object TtsProsodyHintValidator {
    fun apply(
        baseline: TtsProsodyPlan,
        hints: List<TtsProsodyModelHint>
    ): TtsProsodyPlan {
        require(hints.size <= baseline.segments.size) {
            "Model prozodii zwrócił zbyt wiele wskazówek."
        }
        val seen = HashSet<Int>()
        val byIndex = hints.associateBy { hint ->
            require(seen.add(hint.segmentIndex)) {
                "Model prozodii powtórzył identyfikator segmentu."
            }
            hint.segmentIndex.also {
                require(it in baseline.segments.indices) {
                    "Model prozodii wskazał nieistniejący segment."
                }
            }
        }

        val updated = baseline.segments.map { segment ->
            val hint = byIndex[segment.index] ?: return@map segment
            require(hint.expectedText == segment.text) {
                "Tekst segmentu modelu prozodii nie odpowiada tekstowi źródłowemu."
            }

            val emphasis = hint.emphasis.map { range ->
                require(range.endUtf16 <= segment.text.length) {
                    "Zakres akcentowania wykracza poza segment."
                }
                TtsProsodyEmphasis(
                    segment.outputStartUtf16 + range.startUtf16,
                    segment.outputStartUtf16 + range.endUtf16
                )
            }.sortedBy { it.startUtf16 }
            emphasis.zipWithNext().forEach { (left, right) ->
                require(left.endUtf16 <= right.startUtf16) {
                    "Zakresy akcentowania nie mogą się nakładać."
                }
            }

            val protected = segment.rate == TtsSpeechRate.SLOW ||
                segment.style == TtsProsodyStyle.ENUNCIATED
            val requestedRate = hint.rate ?: segment.rate
            val effectiveRate = if (protected && requestedRate == TtsSpeechRate.FAST) {
                segment.rate
            } else if (protected && segment.rate == TtsSpeechRate.SLOW &&
                requestedRate == TtsSpeechRate.NORMAL
            ) {
                TtsSpeechRate.SLOW
            } else {
                requestedRate
            }
            val effectiveStyle = if (
                segment.style == TtsProsodyStyle.ENUNCIATED &&
                hint.style == TtsProsodyStyle.NEUTRAL
            ) {
                segment.style
            } else {
                hint.style ?: segment.style
            }

            segment.copy(
                rate = effectiveRate,
                pitchRange = hint.pitchRange ?: segment.pitchRange,
                style = effectiveStyle,
                pauseAfterMs = maxOf(segment.pauseAfterMs, hint.pauseAfterMs ?: segment.pauseAfterMs),
                emphasis = if (emphasis.isEmpty()) segment.emphasis else emphasis
            )
        }
        return baseline.copy(segments = updated)
    }
}
