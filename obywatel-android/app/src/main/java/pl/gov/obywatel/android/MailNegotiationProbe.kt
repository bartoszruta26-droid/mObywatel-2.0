// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/** Explicit account-setup probe for implicit TLS only. No login, AUTH, mailbox
 * access, messages or credentials. All server text is discarded after parsing. */
internal data class MailNegotiationResult(
    val tls: MailTlsSummary,
    val capabilities: MailCapabilitySummary
) {
    fun reportFields(): String = tls.reportFields() + " " + capabilities.reportFields()
}

internal fun supportsMailNegotiationProbe(account: MailAccountConfig, outgoing: Boolean): Boolean =
    if (outgoing) account.smtpHost.isNotBlank() && !account.smtpStartTls && account.smtpPort.toIntOrNull() == 465
    else account.imapHost.isNotBlank() && account.imapPort.toIntOrNull() == 993

internal fun probeMailNegotiation(
    account: MailAccountConfig,
    outgoing: Boolean,
    log: DiagnosticBuffer = AppDiagnostics.log
): MailNegotiationResult {
    val config = account.validated()
    require(supportsMailNegotiationProbe(config, outgoing))
    val host = if (outgoing) config.smtpHost else config.imapHost
    val port = if (outgoing) 465 else 993
    val protocol = if (outgoing) DiagnosticProtocol.SMTP_TLS else DiagnosticProtocol.IMAP_TLS
    val started = System.nanoTime()
    fun elapsed() = ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(0)
    var stage = DiagnosticStage.TLS_HANDSHAKE
    log.record(DiagnosticLevel.VERBOSE, DiagnosticComponent.MAIL, protocol, stage, DiagnosticOutcome.START, port = port)
    try {
        Socket().use { raw ->
            raw.connect(InetSocketAddress(host, port), 5_000)
            raw.soTimeout = 5_000
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            (factory.createSocket(raw, host, port, true) as SSLSocket).use { tls ->
                tls.soTimeout = 5_000
                tls.enabledProtocols = tls.enabledProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
                tls.sslParameters = tls.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                // Default system trust and peer hostname validation, no exceptions or fallback.
                tls.startHandshake()
                val summary = MailTlsSummary(mailTlsVersion(tls.session.protocol), mailCipherFamily(tls.session.cipherSuite))
                log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.MAIL, protocol, stage, DiagnosticOutcome.OK,
                    port = port, elapsedMillis = elapsed(), tls = summary)
                stage = DiagnosticStage.CAPABILITY_DISCOVERY
                log.record(DiagnosticLevel.VERBOSE, DiagnosticComponent.MAIL, protocol, stage, DiagnosticOutcome.START, port = port)
                val wire = MailProbeWire(tls)
                val capabilities = if (outgoing) {
                    wire.smtpReply("220")
                    wire.command("EHLO localhost")
                    parseSmtpCapabilities(wire.smtpReply("250"))
                } else {
                    val greeting = wire.line()
                    if (!Regex("^\\* (?:OK|PREAUTH)(?: |$)", RegexOption.IGNORE_CASE).containsMatchIn(greeting))
                        throw IOException("IMAP greeting rejected")
                    wire.command("D001 CAPABILITY")
                    parseImapCapabilities(wire.imapCapabilities())
                }
                log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.MAIL, protocol, stage, DiagnosticOutcome.OK,
                    port = port, elapsedMillis = elapsed(), mailCapabilities = capabilities)
                return MailNegotiationResult(summary, capabilities)
            }
        }
    } catch (cancelled: java.util.concurrent.CancellationException) {
        log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.MAIL, protocol, stage,
            DiagnosticOutcome.CANCELLED, port = port, elapsedMillis = elapsed())
        throw cancelled
    } catch (failure: Exception) {
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MAIL, protocol, stage,
            DiagnosticOutcome.ERROR, port = port, elapsedMillis = elapsed(), error = diagnosticError(failure))
        throw failure
    }
}

/** Fixed commands only; bounds apply to every response and the complete read phase. */
private class MailProbeWire(private val socket: SSLSocket) {
    private val input = socket.inputStream.buffered()
    private val output = socket.outputStream
    private val deadline = System.nanoTime() + 10_000_000_000L

    fun command(value: String) {
        check(value == "EHLO localhost" || value == "D001 CAPABILITY")
        output.write((value + "\r\n").toByteArray(Charsets.US_ASCII))
        output.flush()
    }

    fun line(): String {
        val remaining = (deadline - System.nanoTime()) / 1_000_000L
        if (remaining <= 0) throw SocketTimeoutException("Mail probe read deadline")
        socket.soTimeout = remaining.coerceIn(1L, 5_000L).toInt()
        val buffer = ByteArrayOutputStream()
        var cr = false
        repeat(4096) {
            if (System.nanoTime() >= deadline) throw SocketTimeoutException("Mail probe read deadline")
            val byte = input.read()
            if (byte < 0) throw IOException("Mail probe response ended")
            if (cr) {
                if (byte != 10) throw IOException("Invalid mail response line ending")
                return buffer.toString("US-ASCII")
            }
            if (byte == 13) cr = true
            else {
                if (byte < 32 && byte != 9 || byte == 127) throw IOException("Invalid mail response character")
                buffer.write(byte)
            }
        }
        throw IOException("Mail probe response line limit")
    }

    fun smtpReply(code: String): List<String> {
        val lines = mutableListOf<String>()
        repeat(64) {
            val value = line()
            if (value.length < 4 || !value.startsWith(code) || value[3] !in charArrayOf(' ', '-'))
                throw IOException("Unexpected SMTP reply")
            lines.add(value)
            if (value[3] == ' ') return lines
        }
        throw IOException("SMTP response line count limit")
    }

    fun imapCapabilities(): List<String> {
        val capabilities = mutableListOf<String>()
        repeat(64) {
            val value = line()
            if (Regex("^\\* CAPABILITY(?: |$)", RegexOption.IGNORE_CASE).containsMatchIn(value))
                capabilities.add(value)
            else if (Regex("^D001 OK(?: |$)", RegexOption.IGNORE_CASE).containsMatchIn(value)) {
                if (capabilities.isEmpty()) throw IOException("Missing IMAP capability response")
                return capabilities
            } else if (value.startsWith("D001 ", true) || value.startsWith("* BYE", true) || value.startsWith("+"))
                throw IOException("IMAP capability request rejected")
        }
        throw IOException("IMAP response line count limit")
    }
}
