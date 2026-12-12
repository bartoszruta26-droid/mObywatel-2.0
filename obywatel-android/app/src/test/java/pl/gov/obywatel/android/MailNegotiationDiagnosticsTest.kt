// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailNegotiationDiagnosticsTest {
    @Test fun imapCapabilitiesAreAllowlistedAndCaseInsensitive() {
        val result = parseImapCapabilities(listOf(
            "* capability IMAP4rev1 IDLE AUTH=plain AUTH=LOGIN LOGINDISABLED UIDPLUS AUTH=PRIVATE-user@example.org",
            "* CAPABILITY IMAP4rev2 MOVE AUTH=XOAUTH2 AUTH=PLAIN"
        ))
        assertEquals(setOf(MailCapability.IMAP4REV1, MailCapability.IMAP4REV2, MailCapability.IDLE,
            MailCapability.LOGIN_DISABLED, MailCapability.UIDPLUS, MailCapability.MOVE), result.capabilities)
        assertEquals(setOf(MailAuthMechanism.PLAIN, MailAuthMechanism.LOGIN, MailAuthMechanism.XOAUTH2), result.mechanisms)
        assertFalse(result.toString().contains("PRIVATE"))
    }

    @Test fun smtpAuthExtensionsDoNotTreatGreetingAsCapability() {
        val result = parseSmtpCapabilities(listOf(
            "250-example.org AUTH PLAIN",
            "250-AUTH LOGIN PLAIN",
            "250-AUTH=XOAUTH2 UNKNOWN",
            "250 SIZE 12345"
        ))
        assertEquals(setOf(MailAuthMechanism.LOGIN, MailAuthMechanism.PLAIN, MailAuthMechanism.XOAUTH2), result.mechanisms)
        assertEquals(setOf(MailCapability.SIZE), result.capabilities)
        assertTrue(parseSmtpCapabilities(listOf("250 AUTH PLAIN")).mechanisms.isEmpty())
    }

    @Test fun refusalClassificationOnlyUsesKnownProtocolCodes() {
        assertEquals(MailAuthRefusal.CREDENTIALS_REJECTED,
            classifyMailAuthRefusal(DiagnosticProtocol.IMAP_TLS, "[AUTHENTICATIONFAILED] private@example.org"))
        assertEquals(MailAuthRefusal.AUTHORIZATION_DENIED,
            classifyMailAuthRefusal(DiagnosticProtocol.IMAP_TLS, "[AUTHORIZATIONFAILED] arbitrary"))
        assertEquals(MailAuthRefusal.TEMPORARY_FAILURE,
            classifyMailAuthRefusal(DiagnosticProtocol.IMAP_TLS, "[UNAVAILABLE] retry later"))
        assertEquals(MailAuthRefusal.CREDENTIALS_REJECTED,
            classifyMailAuthRefusal(DiagnosticProtocol.SMTP_TLS, "535 5.7.8 private@example.org"))
        assertEquals(MailAuthRefusal.MECHANISM_REJECTED,
            classifyMailAuthRefusal(DiagnosticProtocol.SMTP_TLS, "534 5.7.9 private"))
        assertEquals(MailAuthRefusal.ENCRYPTION_REQUIRED,
            classifyMailAuthRefusal(DiagnosticProtocol.SMTP_TLS, "538 5.7.11 private"))
        assertEquals(MailAuthRefusal.TEMPORARY_FAILURE,
            classifyMailAuthRefusal(DiagnosticProtocol.SMTP_TLS, "454 4.7.0 private"))
        assertEquals(MailAuthRefusal.UNSPECIFIED,
            classifyMailAuthRefusal(DiagnosticProtocol.SMTP_TLS, "unknown private 535 5.7.8"))
        assertEquals(MailAuthRefusal.UNSPECIFIED,
            classifyMailAuthRefusal(DiagnosticProtocol.IMAP_TLS, "unknown [AUTHENTICATIONFAILED]"))
    }

    @Test fun tlsVersionsAndCipherFamiliesAreAllowlisted() {
        assertEquals(MailTlsVersion.TLS_1_3, mailTlsVersion("TLSv1.3"))
        assertEquals(MailTlsVersion.TLS_1_2, mailTlsVersion("TLSv1.2"))
        assertEquals(MailTlsVersion.OTHER, mailTlsVersion("unknown private"))
        assertEquals(MailCipherFamily.AES_GCM, mailCipherFamily("TLS_AES_128_GCM_SHA256"))
        assertEquals(MailCipherFamily.CHACHA20_POLY1305, mailCipherFamily("TLS_CHACHA20_POLY1305_SHA256"))
        assertEquals(MailCipherFamily.OTHER, mailCipherFamily("unknown private"))
    }
}
