// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.text.Normalizer
import org.junit.Assert.*
import org.junit.Test

class MailHeaderUnicodeSearchTest {
    private fun nfd(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
    private fun header(subject: String) =
        MailHeader("INBOX", 1, 1, subject, "Łódź", "a@example.org", 0, false)

    @Test fun findsCanonicalEquivalentsWithoutChangingStoredHeader() {
        for (subject in listOf("Żółć", nfd("Żółć"))) {
            val row = header(subject)
            for (query in listOf("zolc", "ŻÓŁĆ", nfd("Żółć"))) assertTrue(row.matches(query))
            assertEquals(subject, row.subject)
            assertFalse(row.matches("gdansk"))
        }
    }

    @Test fun recognizesUnicodeWordSeparators() {
        val row = header(nfd("Żółć"))
        for (separator in listOf(" ", "\t", "\n", "\u00a0", "\u202f", "\u2003", "\u3000")) {
            assertTrue(row.matches("zolc" + separator + "lodz"))
            assertFalse(row.matches("zolc" + separator + "gdansk"))
        }
        assertTrue(mailSearchTerms("\u00a0\u202f").isEmpty())
    }
}
