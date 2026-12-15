// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailImapPolicyTest {
    @Test fun imapTransportRequiresEncryptedConnection() {
        assertEquals("imaps", imapProtocol(993))
        val tls = imapConnectionProperties(993)
        assertEquals("true", tls.getProperty("mail.imaps.ssl.enable"))
        assertEquals("true", tls.getProperty("mail.imaps.ssl.checkserveridentity"))
        assertEquals("imap", imapProtocol(143))
        val startTls = imapConnectionProperties(143)
        assertEquals("false", startTls.getProperty("mail.imap.ssl.enable"))
        assertEquals("true", startTls.getProperty("mail.imap.starttls.enable"))
        assertEquals("true", startTls.getProperty("mail.imap.starttls.required"))
        assertEquals("true", startTls.getProperty("mail.imap.ssl.checkserveridentity"))
    }

    @Test fun loginCompatibilityIsExplicitAndRetainsTransportProtection() {
        for (port in listOf(993, 143)) {
            val prefix = "mail.${imapProtocol(port)}."
            val automatic = imapConnectionProperties(port)
            val compatibility = imapConnectionProperties(port, ImapPasswordMode.LOGIN_COMPATIBILITY)
            assertNull(automatic.getProperty(prefix + "auth.mechanisms"))
            assertEquals("LOGIN", compatibility.getProperty(prefix + "auth.mechanisms"))
            for (key in listOf("ssl.enable", "ssl.checkserveridentity", "starttls.enable", "starttls.required")) {
                assertEquals(automatic.getProperty(prefix + key), compatibility.getProperty(prefix + key))
            }
        }
        assertEquals(ImapPasswordMode.AUTO, ImapPasswordMode.fromStored(null))
        assertEquals(ImapPasswordMode.AUTO, ImapPasswordMode.fromStored("UNKNOWN"))
        assertEquals(ImapPasswordMode.LOGIN_COMPATIBILITY,
            ImapPasswordMode.fromStored(ImapPasswordMode.LOGIN_COMPATIBILITY.name))
    }

    @Test fun manuallySelectedPasswordModesPreserveTlsAndDefaultMigration() {
        for (port in listOf(993, 143)) {
            val prefix = "mail.${imapProtocol(port)}."
            val plain = imapConnectionProperties(port, ImapPasswordMode.PLAIN)
            val automatic = imapConnectionProperties(port)
            assertEquals("PLAIN", plain.getProperty(prefix + "auth.mechanisms"))
            for (key in listOf("ssl.enable", "ssl.checkserveridentity", "starttls.enable", "starttls.required")) {
                assertEquals(automatic.getProperty(prefix + key), plain.getProperty(prefix + key))
            }
        }
        for (startTls in listOf(false, true)) {
            val prefix = "mail.${smtpProtocol(startTls)}."
            val automatic = smtpConnectionProperties(startTls)
            assertNull(automatic.getProperty(prefix + "auth.mechanisms"))
            for (mode in listOf(SmtpPasswordMode.LOGIN, SmtpPasswordMode.PLAIN)) {
                val manual = smtpConnectionProperties(startTls, mode)
                assertEquals(mode.name, manual.getProperty(prefix + "auth.mechanisms"))
                for (key in listOf("auth", "ssl.enable", "ssl.checkserveridentity", "starttls.enable", "starttls.required")) {
                    assertEquals(automatic.getProperty(prefix + key), manual.getProperty(prefix + key))
                }
            }
        }
        assertEquals(SmtpPasswordMode.AUTO, SmtpPasswordMode.fromStored(null))
        assertEquals(SmtpPasswordMode.AUTO, SmtpPasswordMode.fromStored("UNKNOWN"))
        assertEquals(SmtpPasswordMode.PLAIN, SmtpPasswordMode.fromStored("PLAIN"))
        assertEquals(ImapPasswordMode.PLAIN, ImapPasswordMode.fromStored("PLAIN"))
    }

    @Test fun incomingConnectionPropertiesAreIndependentAndRejectInvalidPorts() {
        val first = imapConnectionProperties(993)
        first.setProperty("mail.imaps.ssl.checkserveridentity", "false")
        val second = imapConnectionProperties(993)
        assertEquals("true", second.getProperty("mail.imaps.ssl.checkserveridentity"))
        assertEquals("imaps", imapProtocol(1993))
        assertEquals("true", imapConnectionProperties(1993).getProperty("mail.imaps.ssl.enable"))
        listOf(-1, 0, 65536).forEach { port ->
            assertTrue(runCatching { imapConnectionProperties(port) }.isFailure)
        }
    }

    @Test fun diagnosticNeverEchoesServerResponseOrSecret() {
        val secret = "PRIVATE-RESPONSE-EXAMPLE"
        val auth = jakarta.mail.AuthenticationFailedException(secret)
        val timeout = jakarta.mail.MessagingException(secret, java.net.SocketTimeoutException(secret))
        val ssl = javax.net.ssl.SSLHandshakeException(secret)
        assertTrue(incomingMailFailureMessage(auth).contains("logowanie"))
        assertTrue(incomingMailFailureMessage(timeout).contains("czas"))
        assertTrue(incomingMailFailureMessage(ssl).contains("TLS"))
        listOf(auth, timeout, ssl).forEach {
            assertFalse(incomingMailFailureMessage(it).contains(secret))
        }
    }

    @Test fun transportFailureWrappedInAuthenticationErrorIsNotReportedAsWrongPassword() {
        val secret = "PRIVATE-RESPONSE-EXAMPLE"
        val wrappedTls = jakarta.mail.AuthenticationFailedException(secret)
        wrappedTls.setNextException(javax.net.ssl.SSLHandshakeException(secret))
        val wrappedDns = jakarta.mail.AuthenticationFailedException(secret)
        wrappedDns.setNextException(java.net.UnknownHostException(secret))
        val wrappedTimeout = jakarta.mail.AuthenticationFailedException(secret)
        wrappedTimeout.setNextException(java.net.SocketTimeoutException(secret))
        assertTrue(incomingMailFailureMessage(wrappedTls).contains("TLS"))
        assertTrue(incomingMailFailureMessage(wrappedDns).contains("DNS"))
        assertTrue(incomingMailFailureMessage(wrappedTimeout).contains("czas"))
        listOf(wrappedTls, wrappedDns, wrappedTimeout).forEach {
            assertFalse(incomingMailFailureMessage(it).contains(secret))
        }
    }

    @Test fun unavailableNetworkRouteIsNotReportedAsWrongPassword() {
        val secret = "PRIVATE-NETWORK-DETAIL"
        val wrapped = jakarta.mail.AuthenticationFailedException(secret)
        wrapped.setNextException(java.net.NoRouteToHostException(secret))
        val message = incomingMailFailureMessage(wrapped)
        assertTrue(message.contains("Brak trasy sieciowej"))
        assertFalse(message.contains(secret))
        assertFalse(message.contains("odrzucił logowanie"))
    }

    @Test fun interruptedConnectionIsNotReportedAsWrongPassword() {
        val secret = "PRIVATE-END-OF-STREAM"
        val wrapped = jakarta.mail.AuthenticationFailedException(secret)
        wrapped.setNextException(java.io.EOFException(secret))
        val message = incomingMailFailureMessage(wrapped)
        assertTrue(message.contains("zakończył połączenie"))
        assertFalse(message.contains(secret))
        assertFalse(message.contains("odrzucił logowanie"))
    }

    @Test fun interruptedSocketDoesNotExposePrivateNetworkDetails() {
        val secret = "PRIVATE-SOCKET-DETAIL"
        val wrapped = jakarta.mail.AuthenticationFailedException(secret)
        wrapped.setNextException(java.net.SocketException(secret))
        val message = incomingMailFailureMessage(wrapped)
        assertTrue(message.contains("zostało przerwane"))
        assertFalse(message.contains(secret))
        assertFalse(message.contains("odrzucił logowanie"))
    }

    @Test fun historyPagesCoverMoreThanPreviousFourThousandLimit() {
        var end = 10453
        val received = mutableListOf<Int>()
        while (true) {
            val page = mailPageRange(end, 150) ?: break
            assertTrue(page.count() <= 150)
            received.addAll(page.toList())
            end = page.first - 1
        }
        assertEquals(10453, received.size)
        assertEquals((1..10453).toSet(), received.toSet())
        assertNull(mailPageRange(0, 150))
        assertEquals(1..9, mailPageRange(9, 150))
    }

    @Test fun folderRolesUseServerAttributesAndLocalizedNames() {
        assertEquals("inbox", MailImapRepository.classifyFolder("INBOX", emptyList()))
        assertEquals("trash", MailImapRepository.classifyFolder("INBOX/Kosz", emptyList()))
        assertEquals("spam", MailImapRepository.classifyFolder("provider/other", listOf("\\Junk")))
        assertEquals("archive", MailImapRepository.classifyFolder("Archiwum", emptyList()))
        assertEquals("other", MailImapRepository.classifyFolder("INBOX/Projekty/2026", emptyList()))
    }

    @Test fun searchUsesCachedMetadataAndUidValidityScopesIdentity() {
        val header = MailHeader("INBOX", 12L, 3L, "Projekt grudniowy", "Anna <anna@example.org>", "test@example.org", 0L, false)
        assertTrue(header.matches(" ANNA projekt "))
        assertTrue(header.matches("test@example.org"))
        assertFalse(header.matches("faktura"))
        assertNotEquals(header.key, header.copy(validity = 13L).key)
        assertNotEquals(header.key, header.copy(folder = "Spam").key)
    }

    @Test fun attachmentNamesAndSizesAreBounded() {
        assertEquals("invoice.pdf", safeMailFileName("../invoice.pdf"))
        assertEquals("zalacznik", safeMailFileName(".."))
        assertArrayEquals(byteArrayOf(1, 2), readMailBytes(byteArrayOf(1, 2).inputStream(), 2))
        assertTrue(runCatching { readMailBytes(byteArrayOf(1, 2, 3).inputStream(), 2) }.isFailure)
    }

    @Test fun attachmentMediaTypesAreSafeAndEmptyFilesFitExactBudget() {
        assertEquals("application/pdf", safeMailMimeType("Application/PDF; name=invoice.pdf"))
        assertEquals("image/png", safeMailMimeType("image/png"))
        assertEquals("application/octet-stream", safeMailMimeType("image/png\r\nX-Injected: yes"))
        assertEquals("application/octet-stream", safeMailMimeType(null))
        assertArrayEquals(byteArrayOf(), readMailBytes(byteArrayOf().inputStream(), 0))
        assertTrue(runCatching { readMailBytes(byteArrayOf(1).inputStream(), 0) }.isFailure)
    }

    @Test fun popUidDistinguishesMessages() {
        val h = MailHeader("INBOX", 0L, 0L, "Test", "", "", 0L, true, "uid-1")
        assertNotEquals(h.key, h.copy(popUid = "uid-2").key)
    }

    @Test fun credentialsAndCacheAreBoundToAccountAndEndpoint() {
        val account = MailAccountConfig(address = "user@example.org", imapHost = "imap.example.org").validated()
        assertEquals("993", account.imapPort)
        assertEquals(account.address, account.login)
        assertNotEquals(account.cacheIdentity(), account.copy(imapHost = "other.example.org").cacheIdentity())
        assertNotEquals(account.cacheIdentity(), account.copy(login = "someone@example.org").cacheIdentity())
        assertTrue(runCatching { account.copy(imapPort = "0").validated() }.isFailure)
    }
}
