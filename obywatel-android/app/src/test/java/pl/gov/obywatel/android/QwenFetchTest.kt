// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QwenFetchTest {
    @Test fun packsHaveUniquePinnedParts() {
        assertEquals(3, qwenPacks.map { it.key }.distinct().size)
        for (pack in qwenPacks) {
            assertTrue(pack.revision.matches(Regex("[a-f0-9]{40}")))
            assertEquals(pack.parts.size, pack.parts.map { it.name }.distinct().size)
            assertTrue(pack.parts.all { it.size > 0 && it.hash.matches(Regex("[a-f0-9]{64}")) })
        }
    }
    @Test fun resumeChecksLongOffsetsAndTotal() {
        assertTrue(validQwenRange("bytes 3000000000-4999999999/5000000000",3000000000L,5000000000L))
        assertFalse(validQwenRange("bytes 0-99/100",50,100))
        assertFalse(validQwenRange(null,0,100))
    }
}
