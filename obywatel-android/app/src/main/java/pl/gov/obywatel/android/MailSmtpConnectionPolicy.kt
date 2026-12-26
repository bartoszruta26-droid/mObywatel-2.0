// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.Properties

internal fun smtpProtocol(startTls: Boolean): String = if (startTls) "smtp" else "smtps"

internal enum class SmtpPasswordMode(val label: String) {
    AUTO("Automatycznie (zwykłe hasło)"), LOGIN("LOGIN"), PLAIN("PLAIN");

    companion object {
        fun fromStored(value: String?): SmtpPasswordMode =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}

/** Same mandatory encryption and authentication for submission and the connection check. */
internal fun smtpConnectionProperties(startTls: Boolean, passwordMode: SmtpPasswordMode = SmtpPasswordMode.AUTO): Properties {
    val protocol = smtpProtocol(startTls)
    return Properties().apply {
        setProperty("mail.$protocol.auth", "true")
        // PLAIN: use the authenticated mailbox itself, without a proxy identity.
        setProperty("mail.$protocol.sasl.authorizationid", "")
        setProperty("mail.$protocol.ssl.checkserveridentity", "true")
        setProperty("mail.$protocol.ssl.enable", (!startTls).toString())
        setProperty("mail.$protocol.starttls.enable", startTls.toString())
        setProperty("mail.$protocol.starttls.required", startTls.toString())
        setProperty("mail.$protocol.connectiontimeout", "15000")
        setProperty("mail.$protocol.timeout", "20000")
        setProperty("mail.$protocol.writetimeout", "20000")
        if (passwordMode != SmtpPasswordMode.AUTO) {
            setProperty("mail.$protocol.auth.mechanisms", passwordMode.name)
        }
    }
}

/** A connection test against a changed outgoing endpoint requires freshly entered credentials. */
internal fun sameSmtpEndpoint(saved: MailAccountConfig, candidate: MailAccountConfig): Boolean =
    saved.smtpHost.isNotBlank() && saved.smtpHost.equals(candidate.smtpHost, ignoreCase = true) &&
        saved.smtpPort == candidate.smtpPort && saved.smtpStartTls == candidate.smtpStartTls

/** A disabled SMTP endpoint may keep the incoming password; enabling a new endpoint requires explicit credentials. */
internal fun mayReuseSavedSmtpPassword(saved: MailAccountConfig?, candidate: MailAccountConfig): Boolean =
    candidate.smtpHost.isBlank() || (saved != null && sameSmtpEndpoint(saved, candidate))

/** Opens and closes authenticated SMTP transport; never constructs or sends a message. */
internal fun testSmtpConnection(account: MailAccountConfig, password: String) {
    require(account.smtpHost.isNotBlank() && password.isNotEmpty())
    val transport = jakarta.mail.Session.getInstance(smtpConnectionProperties(account.smtpStartTls, account.smtpPasswordMode))
        .getTransport(smtpProtocol(account.smtpStartTls))
    try {
        val protocol = if (account.smtpStartTls) DiagnosticProtocol.SMTP_STARTTLS else DiagnosticProtocol.SMTP_TLS
        val port = account.smtpPort.toInt()
        diagnoseMailStage(protocol, DiagnosticStage.CONNECT_AND_AUTH, smtpDiagnosticAuth(account.smtpPasswordMode), port) {
            withExactMailCredentials(account, password, protocol) { login, exact ->
                transport.connect(account.smtpHost, port, login, exact)
            }
        }
    } finally { runCatching { transport.close() } }
}
