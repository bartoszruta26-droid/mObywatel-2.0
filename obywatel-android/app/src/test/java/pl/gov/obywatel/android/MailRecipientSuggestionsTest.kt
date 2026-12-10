// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailRecipientSuggestionsTest {
    @Test fun preservesOrderAndLimit() {
        val contacts = (1..12).map { MailContactCodec.create("Anna $it", "a$it@example.org") }
        assertEquals((1..8).map { "a$it@example.org" }, mailRecipientSuggestions(contacts, "Anna"))
    }

    @Test fun skipsExistingRecipientsAndCaseInsensitiveDuplicates() {
        val contacts = listOf(
            MailContactCodec.create("Anna", "A@example.org"),
            MailContactCodec.create("Anna", "a@example.org"),
            MailContactCodec.create("Anna", "b@example.org"),
            MailContactCodec.create("Anna", "c@example.org"),
            MailContactCodec.create("Jan", "d@example.org")
        )
        assertEquals(listOf("A@example.org", "b@example.org", "c@example.org"), mailRecipientSuggestions(contacts, "Anna"))
        assertEquals(listOf("b@example.org", "c@example.org"), mailRecipientSuggestions(contacts, "a@example.org, Anna"))
        assertEquals(listOf("d@example.org"), mailRecipientSuggestions(contacts, "Jan"))
        assertTrue(mailRecipientSuggestions(contacts, " ").isEmpty())
        assertTrue(mailRecipientSuggestions(contacts, "nieobecny").isEmpty())
    }
}
