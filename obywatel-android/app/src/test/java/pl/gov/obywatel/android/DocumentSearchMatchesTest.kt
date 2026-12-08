// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class DocumentSearchMatchesTest {
    @Test fun matchesPolishNamesWithoutDiacriticsAndWithMultipleWords() {
        assertTrue(documentSearchMatches("  DOWOD  tozsamosci ", "identity", "Dowód tożsamości", "Służba osobista"))
        assertTrue(documentSearchMatches("sluzba osobista", "identity", "Dowód tożsamości", "Służba osobista"))
        assertTrue(documentSearchMatches("bank accounts", "bank_accounts", "Konta bankowe", "Finanse"))
        assertTrue(documentSearchMatches("", "identity", "Dowód tożsamości", "Służba osobista"))
        assertFalse(documentSearchMatches("paszport", "identity", "Dowód tożsamości", "Służba osobista"))
    }
}
