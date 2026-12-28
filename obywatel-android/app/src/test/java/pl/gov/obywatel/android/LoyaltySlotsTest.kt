// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class LoyaltySlotsTest {
    @Test fun deletingFirstPreservesDoubleDigitCards() {
        val fields = (1..25).associate { "loyalty${it}Number" to "00$it" }.toMutableMap()
        fields["loyaltyExtra"] = "keep"
        assertEquals(24, removeLoyaltyCard(fields, 1, 25))
        for (n in 1..24) assertEquals("00${n + 1}", fields["loyalty${n}Number"])
        assertFalse(fields.containsKey("loyalty25Number"))
        assertEquals("keep", fields["loyaltyExtra"])
    }

    @Test fun recoverStaleCountAndKeepOneEmptySlot() {
        val fields = mutableMapOf("loyaltyCardCount" to "1", "loyalty12Qr" to "abc")
        assertEquals(12, loyaltySize(fields))
        assertEquals(11, removeLoyaltyCard(fields, 12, 12))
        assertEquals(1, removeLoyaltyCard(mutableMapOf("loyalty1Store" to "a"), 1, 1))
    }
}
