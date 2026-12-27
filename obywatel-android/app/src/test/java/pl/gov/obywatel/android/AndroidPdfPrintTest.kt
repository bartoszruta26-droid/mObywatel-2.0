// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AndroidPdfPrintTest {
    @Test fun printRangeIsOrderedBoundedAndUnique() {
        assertEquals(listOf(0,1,2), printSelection(3,listOf(0..Int.MAX_VALUE)))
        assertEquals(listOf(0,2,3), printSelection(4,listOf(2..7,0..0,3..3)))
        assertTrue(printSelection(2,listOf(4..5)).isEmpty())
    }
}
