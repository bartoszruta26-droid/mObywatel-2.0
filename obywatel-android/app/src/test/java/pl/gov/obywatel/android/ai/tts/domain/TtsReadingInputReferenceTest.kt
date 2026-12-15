// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class TtsReadingInputReferenceTest {
    @Test fun randomizedUnicodePrefixesMatchCodePointReference() {
        val random = Random(20261215)
        val points = intArrayOf(0x61, 0x105, 0x142, 0x301, 0x20, 0xa, 0x1f642, 0x10437, 0x10ffff)
        repeat(10000) {
            val source = buildString {
                repeat(random.nextInt(0, 257)) {
                    appendCodePoint(points[random.nextInt(points.size)])
                }
            }
            val limit = random.nextInt(1, 520)
            var units = 0
            val expected = buildString {
                for (point in source.codePoints().toArray()) {
                    val width = Character.charCount(point)
                    if (width > limit - units) break
                    appendCodePoint(point)
                    units += width
                }
            }
            val result = limitReadingInput(source, limit)
            assertEquals(expected, result.text)
            assertEquals(source.length > limit, result.truncated)
            val repeated = limitReadingInput(result.text, limit)
            assertEquals(result.text, repeated.text)
            assertFalse(repeated.truncated)
        }
    }

    @Test fun invalidLimitsAreRejected() {
        for (limit in listOf(0, -1, Int.MIN_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) {
                limitReadingInput("test", limit)
            }
        }
    }
}
