// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailTransportCredentialsTest {
    private val account = MailAccountConfig(address = "synthetic@example.invalid", login = "synthetic-login")
    @Test fun exactPasswordReachesConnectionCallback() {
        for (fixture in listOf(" synthetic Żółć ! @ # \\ \" ", "  ", "🔑e\u0301", "x".repeat(1025))) {
            val result = withExactMailCredentials(account, fixture) { login, supplied ->
                assertEquals(account.login, login)
                assertSame(fixture, supplied)
                true
            }
            assertTrue(result)
        }
    }

    @Test fun emptyInputNeverInvokesTransportAndLoginFallbackIsConsistent() {
        var calls = 0
        assertThrows(IllegalArgumentException::class.java) {
            withExactMailCredentials(account, "") { _, _ -> calls++ }
        }
        assertEquals(0, calls)
        withExactMailCredentials(account.copy(login = ""), "fixture") { login, _ ->
            assertEquals(account.address, login)
        }
    }
}
