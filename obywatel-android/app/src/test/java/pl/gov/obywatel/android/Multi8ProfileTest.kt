// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class Multi8ProfileTest {
    @Test fun invalidMixIsIgnored() {
        for (text in listOf(null,"0,0,0,0,0,0,0,0","NaN,1,1,1,1,1,1,1","1,0","-1,1,1,1,1,1,1,1"))
            assertNull(multi8Profile(text))
    }

    @Test fun editorRoundTripOnlyChangesTargetRow() {
        val w = checkNotNull(multi8Profile("1,1,0,0,0,0,0,0"))
        assertArrayEquals(w,multi8Profile(w.joinToString(","))!!,1e-10)
        val rows = FloatArray(16) { it.toFloat() }
        val mixed = multi8Mix(rows,7,w)
        assertArrayEquals(rows.take(14).toFloatArray(),mixed.take(14).toFloatArray(),0f)
        assertEquals(1f,mixed[14],0f)
        assertEquals(2f,mixed[15],0f)
    }
}
