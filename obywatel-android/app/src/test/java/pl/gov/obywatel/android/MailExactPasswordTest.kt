// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailExactPasswordTest {
    @Test fun nonemptyEnteredPasswordIsUnmodifiedAndNeverReadsSavedValue() {
        val fixtures = listOf(" synthetic Żółć ! @ # \\ \" ", "  ", "🔑e\u0301", "x".repeat(1025))
        fixtures.forEach { input ->
            assertSame(input, selectedMailPassword(input) { error("Saved supplier must not be called") })
        }
    }

    @Test fun emptyInputUsesExactSavedPasswordOrEmptyWhenUnavailable() {
        val saved = "  synthetic password 🔑  "
        assertSame(saved, selectedMailPassword("") { saved })
        assertEquals("", selectedMailPassword("") { null })
        assertEquals("", selectedMailPassword("") { "" })
    }
}
