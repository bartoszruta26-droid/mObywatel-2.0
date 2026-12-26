// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailSmtpConnectionPolicyTest {
    @Test fun directTlsAndStartTlsBothRequireAuthenticationAndServerIdentity() {
        for (startTls in listOf(false, true)) {
            val protocol = smtpProtocol(startTls)
            assertEquals(if (startTls) "smtp" else "smtps", protocol)
            val properties = smtpConnectionProperties(startTls)
            assertEquals("", properties.getProperty("mail.$protocol.sasl.authorizationid"))
            assertEquals("true", properties.getProperty("mail.$protocol.auth"))
            assertEquals("true", properties.getProperty("mail.$protocol.ssl.checkserveridentity"))
            assertEquals((!startTls).toString(), properties.getProperty("mail.$protocol.ssl.enable"))
            assertEquals(startTls.toString(), properties.getProperty("mail.$protocol.starttls.enable"))
            assertEquals(startTls.toString(), properties.getProperty("mail.$protocol.starttls.required"))
            assertEquals("15000", properties.getProperty("mail.$protocol.connectiontimeout"))
            assertEquals("20000", properties.getProperty("mail.$protocol.timeout"))
            assertEquals("20000", properties.getProperty("mail.$protocol.writetimeout"))
        }
    }

    @Test fun explicitPasswordModesPreserveMandatoryEncryption() {
        for (startTls in listOf(false, true)) {
            val protocol = smtpProtocol(startTls)
            val otherProtocol = smtpProtocol(!startTls)
            for (mode in listOf(SmtpPasswordMode.LOGIN, SmtpPasswordMode.PLAIN)) {
                val properties = smtpConnectionProperties(startTls, mode)
                assertEquals(mode.name, properties.getProperty("mail.$protocol.auth.mechanisms"))
                assertEquals("true", properties.getProperty("mail.$protocol.auth"))
                assertEquals("true", properties.getProperty("mail.$protocol.ssl.checkserveridentity"))
                assertEquals((!startTls).toString(), properties.getProperty("mail.$protocol.ssl.enable"))
                assertEquals(startTls.toString(), properties.getProperty("mail.$protocol.starttls.required"))
                assertNull(properties.getProperty("mail.$otherProtocol.auth.mechanisms"))
            }
            assertNull(smtpConnectionProperties(startTls, SmtpPasswordMode.AUTO)
                .getProperty("mail.$protocol.auth.mechanisms"))
        }
    }

    @Test fun savedAuthenticationModeHandlesMissingAndUnrecognizedValues() {
        assertEquals(SmtpPasswordMode.AUTO, SmtpPasswordMode.fromStored(null))
        assertEquals(SmtpPasswordMode.AUTO, SmtpPasswordMode.fromStored("UNKNOWN"))
        for (mode in SmtpPasswordMode.entries) {
            assertEquals(mode, SmtpPasswordMode.fromStored(mode.name))
        }
    }

    @Test fun savedPasswordIsNotReusedForChangedOutgoingEndpoint() {
        val saved = MailAccountConfig(address = "user@example.org", login = "user@example.org",
            imapHost = "imap.example.org", smtpHost = "smtp.example.org")
        assertTrue(sameSmtpEndpoint(saved, saved.copy(smtpHost = "SMTP.EXAMPLE.ORG")))
        assertFalse(sameSmtpEndpoint(saved, saved.copy(smtpHost = "other.example.org")))
        assertFalse(sameSmtpEndpoint(saved, saved.copy(smtpPort = "587")))
        assertFalse(sameSmtpEndpoint(saved, saved.copy(smtpStartTls = true)))
    }
    @Test fun savingSettingsRequiresFreshPasswordForChangedSmtpEndpoint() {
        val saved = MailAccountConfig(address = "user@example.org", login = "user@example.org",
            imapHost = "imap.example.org", smtpHost = "smtp.example.org")
        assertTrue(mayReuseSavedSmtpPassword(saved, saved))
        assertTrue(mayReuseSavedSmtpPassword(saved, saved.copy(smtpHost = "SMTP.EXAMPLE.ORG")))
        assertFalse(mayReuseSavedSmtpPassword(saved, saved.copy(smtpHost = "other.example.org")))
        assertFalse(mayReuseSavedSmtpPassword(saved, saved.copy(smtpPort = "587")))
        assertFalse(mayReuseSavedSmtpPassword(saved, saved.copy(smtpStartTls = true)))
        val disabled = saved.copy(smtpHost = "")
        assertTrue(mayReuseSavedSmtpPassword(saved, disabled))
        assertFalse(mayReuseSavedSmtpPassword(disabled, saved))
        assertFalse(mayReuseSavedSmtpPassword(null, saved))
    }
}
