// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailRecipientSeparatorTest {
    private val address = "anna@example.org"

    @Test fun replacesOnlyCurrentRecipient() {
        assertEquals(address, mailApplySuggestion("anna", address))
        assertEquals(address, mailApplySuggestion("\"Kowalski, Jan\"", address))
        assertEquals("first@example.org, $address",
            mailApplySuggestion("first@example.org, \"Kowalski, Jan\"", address))
        assertEquals("\"Kowalski, Jan\" <jan@example.org>, $address",
            mailApplySuggestion("\"Kowalski, Jan\" <jan@example.org>, anna", address))
    }

    @Test fun preservesCommentsAndEscapedQuotes() {
        assertEquals("first@example.org (A, B (C, D)), $address",
            mailApplySuggestion("first@example.org (A, B (C, D)), anna", address))
        assertEquals("first@example.org, $address",
            mailApplySuggestion("first@example.org, \"A\\\", B\"", address))
        assertEquals("first@example.org, $address",
            mailApplySuggestion("first@example.org, \"incomplete, name", address))
        assertEquals("first@example.org, $address",
            mailApplySuggestion("first@example.org, user@[example,local]", address))
    }

    @Test fun findsQuotedContactAndExcludesAlreadySelectedAddresses() {
        val contact = MailContactCodec.create("Kowalski, Jan", "jan@example.org")
        assertEquals(listOf("jan@example.org"),
            mailRecipientSuggestions(listOf(contact), "\"Kowalski, Jan\""))
        assertTrue(mailRecipientSuggestions(listOf(contact),
            "\"Kowalski, Jan\" <jan@example.org>, Kowalski").isEmpty())
    }
}
