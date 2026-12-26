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

    @Test fun plainUsesTlsProviderSettingsAndPreservesCredentials() {
        val imap = imapConnectionProperties(993, ImapPasswordMode.PLAIN)
        val smtp = smtpConnectionProperties(false, SmtpPasswordMode.PLAIN)
        assertEquals("PLAIN", imap.getProperty("mail.imaps.auth.mechanisms"))
        assertEquals("PLAIN", smtp.getProperty("mail.smtps.auth.mechanisms"))
        val fixture = " Żółć + test "
        withExactMailCredentials(account.copy(login = "", imapPasswordMode = ImapPasswordMode.PLAIN), fixture) { login, password ->
            assertEquals(account.address, login)
            assertSame(fixture, password)
        }
    }

    @Test fun diagnosticSummaryExcludesAccountAndServerText() {
        val failure = jakarta.mail.AuthenticationFailedException("535 sensitive-reply")
        val report = mailCheckSummary(account.copy(smtpHost = "private.invalid"), true, false, failure)
        assertTrue(report.contains("passwordSource=SAVED"))
        assertTrue(report.contains("loginSource=EXPLICIT_LOGIN"))
        assertTrue(report.contains("refusal=CREDENTIALS_REJECTED"))
        for (privateText in listOf(account.address, account.login, "private.invalid", "sensitive-reply"))
            assertFalse(report.contains(privateText))
        val incoming = mailCheckSummary(account.copy(login = "", imapHost = "private.invalid"), false, true)
        assertTrue(incoming.contains("loginSource=ACCOUNT_ADDRESS passwordSource=ENTERED"))
        assertEquals(MailAuthRefusal.CREDENTIALS_REJECTED,
            classifyMailAuthRefusal(DiagnosticProtocol.IMAP_TLS, "A1 NO Authentication failed."))
        assertEquals(MailAuthRefusal.UNSPECIFIED,
            classifyMailAuthRefusal(DiagnosticProtocol.IMAP_TLS, "A1 NO other error"))
    }

    @Test fun explicitAddressSelectionReplacesStaleLoginWithoutChangingPassword() {
        val edited = account.copy(imapHost = "imap.example.invalid", smtpHost = "smtp.example.invalid")
            .withEditedAddress("next@example.invalid")
        assertTrue(mailCheckSummary(edited, false, true).contains("loginMatchesAddress=false"))
        val selected = edited.useAddressForLogin().validated()
        val secret = " synthetic Ż! "
        withExactMailCredentials(selected, secret) { login, password ->
            assertEquals("next@example.invalid", login)
            assertSame(secret, password)
        }
        for (smtp in listOf(false, true)) {
            assertTrue(mailCheckSummary(selected, smtp, true).contains("loginMatchesAddress=true"))
        }
        assertEquals(MailAuthRefusal.CREDENTIALS_REJECTED,
            classifyMailAuthRefusal(DiagnosticProtocol.IMAP_TLS, "Authentication failed."))
    }

    @Test fun legacyLoginAvoidsLossyOctets() {
        val legacy = account.copy(imapPasswordMode = ImapPasswordMode.LOGIN_COMPATIBILITY)
        assertEquals(ImapPasswordMode.LOGIN_COMPATIBILITY, legacy.imapModeForCredentials("ascii"))
        assertEquals(ImapPasswordMode.PLAIN, legacy.imapModeForCredentials("Żółć🔑"))
        assertEquals(ImapPasswordMode.PLAIN, legacy.copy(login = "uż").imapModeForCredentials("ascii"))
        assertEquals(ImapPasswordMode.AUTO, account.imapModeForCredentials("Żółć"))
    }

    @Test fun pastedMailArtifactsAreDetectedWithoutChangingInput() {
        for (sample in listOf("abc\r\n", "a\u200Bb", "\uFEFFabc", "abc ", " abc", "a\u2028b")) {
            assertTrue(sample.hasMailInputArtifacts())
            assertSame(sample, selectedMailPassword(sample) { error("Unexpected saved password") })
        }
        assertFalse("".hasMailInputArtifacts())
        assertFalse("Żółć !".hasMailInputArtifacts())
    }
}
