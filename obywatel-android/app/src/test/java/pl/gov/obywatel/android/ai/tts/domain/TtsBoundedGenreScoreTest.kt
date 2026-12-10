// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TtsBoundedGenreScoreTest {
    @Test fun stopsConsumingMatchesAtScoreCap() {
        var visited = 0
        val matches = sequence { repeat(10000) { visited++; yield(it) } }
        assertEquals(20, boundedGenreScore(matches, 3))
        assertEquals(7, visited)
    }

    @Test fun preservesScoreForAllExistingWeightsAndSmallCounts() {
        for (weight in 2..4) for (count in 0..30) {
            assertEquals((count * weight).coerceAtMost(20), boundedGenreScore((0 until count).asSequence(), weight))
        }
    }

    @Test fun classifierRetainsCappedScoreForRepeatedEducationalText() {
        val result = TtsTextGenreClassifier.classify("lekcja ".repeat(100))
        assertEquals(TtsTextGenre.EDUCATIONAL, result.primaryGenre)
        assertEquals(20, result.genres.first().score)
    }
}
