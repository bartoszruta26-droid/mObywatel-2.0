// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.text.Normalizer
import org.junit.Assert.*
import org.junit.Test

class MailContactSearchCacheTest {
    @Test fun preparedSearchMatchesExistingTextSearch() {
        val contacts = listOf(
            MailContactCodec.create("Żaneta Łącka", "zaneta@example.org", listOf("Rehabilitacja")),
            MailContactCodec.create(Normalizer.normalize("Łódź", Normalizer.Form.NFD), "lodz@example.org"),
            MailContactCodec.create("François", "francois@example.org", listOf("Zespół"))
        )
        for (query in listOf("zaneta", "ŁĄCKA", "  lodz ", "rehabilitacja", "@example.org", "François", "zespol", "", "  ", "nieobecny")) {
            val term = MailContactSearchTerm(query)
            val expected = contacts.filter { contact ->
                matchesContactSearch((listOf(contact.name) + contact.emails + contact.groups).joinToString(" "), query)
            }
            assertEquals(expected, contacts.filter { it.matches(term) })
            assertEquals(expected, filterMailContacts(contacts, query, null))
        }
        assertSame(contacts, filterMailContacts(contacts, "", null))
        assertEquals(listOf(contacts[0]), filterMailContacts(contacts, "zaneta", "Rehabilitacja"))
    }

    @Test fun editedContactUsesFreshSearchText() {
        val original = MailContactCodec.create("Żaneta Łącka", "old@example.org", listOf("Stara grupa"))
        assertTrue(original.matches("zaneta"))
        assertTrue(original.matches("old@example.org"))
        val edited = MailContactCodec.edit(original, "Anna Nowak", "new@example.org", "Nowa grupa")
        assertTrue(edited.matches("anna"))
        assertTrue(edited.matches("new@example.org"))
        assertTrue(edited.matches("nowa grupa"))
        assertFalse(edited.matches("zaneta"))
        assertFalse(edited.matches("old@example.org"))
        assertFalse(edited.matches("stara grupa"))
        assertTrue(original.matches("zaneta"))
    }

    @Test fun recipientSuggestionsPreserveOrderLimitAndExclusions() {
        val contacts = (0..11).map { MailContactCodec.create("Anna $it", "anna$it@example.org") }
        val expected = (1..8).map { "anna$it@example.org" }
        repeat(3) {
            assertEquals(expected, mailRecipientSuggestions(contacts, "anna0@example.org, \"Anna"))
        }
        assertEquals((0..7).map { "anna$it@example.org" }, mailRecipientSuggestions(contacts, "Anna"))
    }
}
