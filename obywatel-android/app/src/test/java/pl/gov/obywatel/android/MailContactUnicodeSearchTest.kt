// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.text.Normalizer
import org.junit.Assert.*
import org.junit.Test

class MailContactUnicodeSearchTest {
    @Test fun matchesCanonicallyEquivalentPolishNames() {
        for (name in listOf("Żaneta Łącka", "Gęś", "Świętoń", "Ćma", "Źródło", "Wójcik", "Zażółć gęślą jaźń", "Łódź")) {
            val decomposed = Normalizer.normalize(name, Normalizer.Form.NFD)
            assertTrue(matchesContactSearch(name, decomposed))
            assertTrue(matchesContactSearch(decomposed, name))
            assertTrue(matchesContactSearch(decomposed.uppercase(), name))
            assertFalse(matchesContactSearch(decomposed, "nieobecny"))
        }
        assertTrue(matchesContactSearch("Z\u0307aneta Ła\u0328cka", "zaneta lacka"))
    }

    @Test fun normalizesWithoutRemovingUnrelatedAccents() {
        assertTrue(matchesContactSearch("Jose\u0301", "José"))
        assertFalse(matchesContactSearch("José", "Jose"))
        assertTrue(matchesContactSearch("Anna Nowak", " NOWAK "))
        assertTrue(matchesContactSearch("Anna Nowak", ""))
    }

    @Test fun preservesOriginalContactAndAddress() {
        val name = "Z\u0307aneta Ła\u0328cka"
        val contact = MailContactCodec.create(name, "anna@example.org")
        assertTrue(contact.matches("zaneta lacka"))
        assertEquals(name, contact.name)
        assertEquals(listOf("anna@example.org"), contact.emails)
    }
}
