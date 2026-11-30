// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsProsodyLanguageModelTest {
    @Test
    fun requestContainsOnlyNormalizedClausesAndBoundedControls() {
        val normalized = TtsPolishTextNormalizer.normalize(
            "Uwaga: należy sprawdzić dawkę 5 mg.",
            TtsProsodyProfile.MEDICAL
        )
        val request = TtsProsodyModelRequest.fromPlan(
            normalized.prosodyPlan,
            TtsProsodyProfile.MEDICAL
        )

        assertEquals(normalized.prosodyPlan.segments.size, request.segments.size)
        assertTrue(request.segments.any { it.protected })
        assertEquals(normalized.prosodyPlan.segments[0].text, request.segments[0].text)
    }

    @Test
    fun modelMayAdjustNonCriticalStyleWithoutChangingTextOrSourceOffsets() {
        val baseline = TtsPolishTextNormalizer.normalize("Witaj.").prosodyPlan
        val original = baseline.segments.single()
        val enriched = TtsProsodyHintValidator.apply(
            baseline,
            listOf(
                TtsProsodyModelHint(
                    segmentIndex = 0,
                    expectedText = original.text,
                    rate = TtsSpeechRate.FAST,
                    pitchRange = TtsPitchRange.WIDE,
                    pauseAfterMs = 500
                )
            )
        )

        assertEquals(original.text, enriched.segments.single().text)
        assertEquals(original.sourceStartUtf16, enriched.segments.single().sourceStartUtf16)
        assertEquals(TtsSpeechRate.FAST, enriched.segments.single().rate)
        assertEquals(TtsPitchRange.WIDE, enriched.segments.single().pitchRange)
        assertEquals(500, enriched.segments.single().pauseAfterMs)
    }

    @Test
    fun languageModelCannotAccelerateOrFlattenAnImportantWarning() {
        val baseline = TtsPolishTextNormalizer.normalize(
            "Uwaga: nie wolno przekraczać dawki."
        ).prosodyPlan
        val warning = baseline.segments.first()
        assertTrue(warning.rate == TtsSpeechRate.SLOW)

        val enriched = TtsProsodyHintValidator.apply(
            baseline,
            listOf(
                TtsProsodyModelHint(
                    segmentIndex = warning.index,
                    expectedText = warning.text,
                    rate = TtsSpeechRate.FAST,
                    style = TtsProsodyStyle.NEUTRAL,
                    pauseAfterMs = 0
                )
            )
        )
        val protected = enriched.segments.first()

        assertEquals(TtsSpeechRate.SLOW, protected.rate)
        assertEquals(TtsProsodyStyle.ENUNCIATED, protected.style)
        assertTrue(protected.pauseAfterMs >= warning.pauseAfterMs)
    }

    @Test
    fun rejectsStaleTextAndUnknownOrDuplicateSegmentIds() {
        val baseline = TtsPolishTextNormalizer.normalize("Witaj.").prosodyPlan
        val segment = baseline.segments.single()

        assertThrows(IllegalArgumentException::class.java) {
            TtsProsodyHintValidator.apply(
                baseline,
                listOf(TtsProsodyModelHint(0, "Inny tekst"))
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            TtsProsodyHintValidator.apply(
                baseline,
                listOf(TtsProsodyModelHint(3, segment.text))
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            TtsProsodyHintValidator.apply(
                baseline,
                listOf(
                    TtsProsodyModelHint(0, segment.text),
                    TtsProsodyModelHint(0, segment.text)
                )
            )
        }
    }

    @Test
    fun rejectsEmphasisRangesOutsideSegmentOrOverlapping() {
        val baseline = TtsPolishTextNormalizer.normalize("Witaj świecie.").prosodyPlan
        val segment = baseline.segments.single()

        assertThrows(IllegalArgumentException::class.java) {
            TtsProsodyHintValidator.apply(
                baseline,
                listOf(
                    TtsProsodyModelHint(
                        0, segment.text,
                        emphasis = listOf(TtsProsodyModelEmphasis(0, segment.text.length + 1))
                    )
                )
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            TtsProsodyHintValidator.apply(
                baseline,
                listOf(
                    TtsProsodyModelHint(
                        0, segment.text,
                        emphasis = listOf(
                            TtsProsodyModelEmphasis(0, 5),
                            TtsProsodyModelEmphasis(3, 7)
                        )
                    )
                )
            )
        }
    }

    @Test
    fun modelCannotRequestUnboundedPauseOrTooManyEmphasisRanges() {
        assertThrows(IllegalArgumentException::class.java) {
            TtsProsodyModelHint(0, "tekst", pauseAfterMs = 1_501)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TtsProsodyModelHint(
                0, "tekst",
                emphasis = (0..32).map { TtsProsodyModelEmphasis(0, 1) }
            )
        }
    }
}
