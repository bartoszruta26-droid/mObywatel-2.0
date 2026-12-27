// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailAccountConfigTest {
    @Test fun o2ProfilesSelectOnlyOneIncomingProtocolAndKeepTls() {
        val base = MailAccountConfig(address = "user@o2.pl")
        val imap = base.withO2Profile().validated()
        assertEquals("poczta.o2.pl", imap.imapHost)
        assertEquals("993", imap.imapPort)
        assertTrue(imap.pop3Host.isBlank())
        assertEquals("user@o2.pl", imap.login)
        assertEquals("poczta.o2.pl", imap.smtpHost)
        assertEquals("465", imap.smtpPort)
        assertFalse(imap.smtpStartTls)
        val pop = imap.withO2Profile(usePop3 = true).validated()
        assertTrue(pop.imapHost.isBlank())
        assertEquals("poczta.o2.pl", pop.pop3Host)
        assertEquals("995", pop.pop3Port)
        assertFalse(pop.smtpStartTls)
    }

    private val config = MailAccountConfig(address = " user@example.org ", pop3Host = "pop.example.org", smtpHost = "smtp.example.org")
    @Test fun defaultsAndLoginAreValidated() {
        val valid = config.validated()
        assertEquals("user@example.org", valid.address)
        assertEquals(valid.address, valid.login)
        assertEquals("995", valid.pop3Port)
        assertEquals("465", valid.smtpPort)
        assertFalse(valid.smtpStartTls)
    }
    @Test fun changingAddressClearsDerivedLoginButPreservesCustomLogin() {
        val original = config.validated()
        val changed = original.withEditedAddress("other@example.org")
        assertEquals("", changed.login)
        assertEquals("other@example.org", changed.validated().login)
        val custom = original.copy(login = "custom-account")
        assertEquals("custom-account", custom.withEditedAddress("other@example.org").validated().login)
    }
    @Test fun invalidSettingsAreRejected() {
        assertTrue(runCatching { config.copy(address = "invalid").validated() }.isFailure)
        assertTrue(runCatching { config.copy(pop3Port = "65536").validated() }.isFailure)
        assertTrue(runCatching { config.copy(smtpPort = "").validated() }.isFailure)
        assertTrue(runCatching { config.copy(pop3Host = "https://pop.example.org").validated() }.isFailure)
    }

    @Test fun o2ProfileReplacesStaleLoginAndRequiresVerificationForNewSecrets() {
        val account = MailAccountConfig(address = " user@o2.pl ", login = "old").withO2Profile()
        assertEquals("user@o2.pl", account.login)
        val saved = account.validated()
        assertTrue(account.needsO2Check(null, false))
        assertTrue(account.needsO2Check(saved, true))
        assertFalse(account.needsO2Check(saved, false))
        assertTrue(account.copy(login = "other").needsO2Check(saved, false))
        assertTrue(account.copy(imapPasswordMode = ImapPasswordMode.PLAIN).needsO2Check(saved, false))
        assertFalse(account.withO2Profile(usePop3 = true).needsO2Check(saved, true))
    }
}
