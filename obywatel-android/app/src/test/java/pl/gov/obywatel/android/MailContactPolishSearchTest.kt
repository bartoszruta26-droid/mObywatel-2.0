// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailContactPolishSearchTest {
    @Test fun matchesPolishNamesInBothDirectionsAndPreservesAddress() {
        val accented = MailContactCodec.create("Żaneta Łącka", "a@example.org", listOf("Zażółć"))
        val plain = MailContactCodec.create("Zaneta Lacka", "b@example.org")
        assertTrue(accented.matches("zaneta lacka"))
        assertTrue(plain.matches("ŻANETA ŁĄCKA"))
        assertTrue(accented.matches("zazolc"))
        assertTrue(accented.matches(" @EXAMPLE.ORG "))
        assertFalse(accented.matches("nieobecny"))
        assertTrue(accented.matches(""))
        assertEquals("Żaneta Łącka", accented.name)
        assertEquals(listOf("a@example.org"), accented.emails)
        assertEquals(listOf("a@example.org", "b@example.org"),
            mailRecipientSuggestions(listOf(accented, plain), "zaneta lacka"))
        assertEquals(listOf(accented), filterMailContacts(listOf(accented, plain), "zaneta", "Zażółć"))
    }
}
