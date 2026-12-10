// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailRecipientOpenQuoteTest {
    @Test fun suggestsWhileQuotedNameIsStillBeingTyped() {
        val contact = MailContactCodec.create("Kowalski, Jan", "jan@example.org")
        val contacts = listOf(contact)
        assertEquals(listOf("jan@example.org"), mailRecipientSuggestions(contacts, "\"Kowalski, Ja"))
        assertEquals(listOf("jan@example.org"), mailRecipientSuggestions(contacts, "first@example.org, \"Kowalski, Ja"))
        assertEquals(listOf("jan@example.org"), mailRecipientSuggestions(contacts, "\"Kowalski, Jan\""))
        assertTrue(mailRecipientSuggestions(contacts, "\"").isEmpty())
        assertTrue(mailRecipientSuggestions(contacts, "jan@example.org, \"Kowalski, Ja").isEmpty())
    }

    @Test fun decodesEscapedQuotesAndBackslashesInDisplayNames() {
        val contact = MailContactCodec.create("A\", B\\C", "abc@example.org")
        assertEquals(listOf("abc@example.org"), mailRecipientSuggestions(listOf(contact), "\"A\\\", B"))
        assertEquals(listOf("abc@example.org"), mailRecipientSuggestions(listOf(contact), "\"A\\\", B\\\\C\""))
    }

    @Test fun preservesOrdinarySearchAndRecipientReplacement() {
        val contact = MailContactCodec.create("Żaneta Łącka", "zaneta@example.org")
        assertEquals(listOf("zaneta@example.org"), mailRecipientSuggestions(listOf(contact), "zaneta"))
        assertEquals(listOf("zaneta@example.org"), mailRecipientSuggestions(listOf(contact), "\"zaneta lac"))
        assertEquals("first@example.org, zaneta@example.org",
            mailApplySuggestion("first@example.org, \"zaneta lac", "zaneta@example.org"))
    }
}
