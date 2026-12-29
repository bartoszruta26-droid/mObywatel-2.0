// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class Multi8FlacTest {
    @Test fun noSkippedOrRepeatedFragments() {
        for (start in 0..28) for (buffer in 2..10) {
            val groups = flacBlocks(start,28,buffer)
            assertEquals((start until 28).toList(),groups.flatMap { it.toList() })
            assertTrue(groups.all { it.count() in 1..10 })
        }
    }

    @Test fun markersFollowAudioWithoutExtraSilence() {
        assertEquals(listOf(0L,1000L,1500L),flacOffsets(listOf(92000L,46000L,92000L)))
        assertEquals(1L,flacOffsets(listOf(46L,46L,46L)).last())
        assertTrue(runCatching { flacOffsets(listOf(0L)) }.isFailure)
    }
}
