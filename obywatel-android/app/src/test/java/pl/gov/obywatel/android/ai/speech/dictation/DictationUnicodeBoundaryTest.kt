// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.dictation

import org.junit.Assert.assertEquals
import org.junit.Test

class DictationUnicodeBoundaryTest {
    private val source = "A\uD83E\uDD8AB"

    @Test fun collapsedCursorInsidePairMovesAfterWholeCharacter() {
        assertEquals(DictationInsertion("A\uD83E\uDD8AXB", 4), insertDictationSuggestion(source, 2, 2, null, "X"))
        assertEquals(DictationInsertion("A\uD83E\uDD8AXB", 4),
            insertDictationSuggestion(source, 4, 4, DictationInsertionTarget(source, 2, 2), "X"))
    }

    @Test fun partialSelectionExpandsToWholeCharacterInBothDirections() {
        for ((start, end) in listOf(2 to 3, 1 to 2, 2 to 1)) {
            assertEquals(DictationInsertion("AXB", 2), insertDictationSuggestion(source, start, end, null, "X"))
        }
        assertEquals(DictationInsertion("X\uD83E\uDD8AB", 1), insertDictationSuggestion(source, 0, 1, null, "X"))
        assertEquals(DictationInsertion("X", 1), insertDictationSuggestion(source, -3, 99, null, "X"))
    }
}
