// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.Properties

internal fun smtpProtocol(startTls: Boolean): String = if (startTls) "smtp" else "smtps"

/** Same mandatory encryption and authentication for submission and the connection check. */
internal fun smtpConnectionProperties(startTls: Boolean): Properties {
    val protocol = smtpProtocol(startTls)
    return Properties().apply {
        setProperty("mail.$protocol.auth", "true")
        setProperty("mail.$protocol.ssl.checkserveridentity", "true")
        setProperty("mail.$protocol.ssl.enable", (!startTls).toString())
        setProperty("mail.$protocol.starttls.enable", startTls.toString())
        setProperty("mail.$protocol.starttls.required", startTls.toString())
        setProperty("mail.$protocol.connectiontimeout", "15000")
        setProperty("mail.$protocol.timeout", "20000")
        setProperty("mail.$protocol.writetimeout", "20000")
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
    require(account.smtpHost.isNotBlank() && password.isNotBlank())
    val transport = jakarta.mail.Session.getInstance(smtpConnectionProperties(account.smtpStartTls))
        .getTransport(smtpProtocol(account.smtpStartTls))
    try {
        transport.connect(account.smtpHost, account.smtpPort.toInt(), account.login.ifBlank { account.address }, password)
    } finally { runCatching { transport.close() } }
}
