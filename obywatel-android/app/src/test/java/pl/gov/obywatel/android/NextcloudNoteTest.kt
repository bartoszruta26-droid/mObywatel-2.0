// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class NextcloudNoteTest {
    @Test fun contentMatchesSelection() {
        assertEquals("Cześć", validatedNoteContent(3L, "3", "Cześć"))
        assertTrue(runCatching { validatedNoteContent(3L, 4, "other") }.isFailure)
        assertTrue(runCatching { validatedNoteContent(3L, 3, 42) }.isFailure)
    }

    @Test fun onlyCanonicalPositiveIds() {
        for (value in listOf(1, 1L, "1")) assertEquals(1L, nextcloudNoteId(value))
        for (bad in listOf(null, "01", 0, -1, 1.5, "+1", "../1", "9223372036854775808")) {
            assertNull(nextcloudNoteId(bad))
        }
    }
}
