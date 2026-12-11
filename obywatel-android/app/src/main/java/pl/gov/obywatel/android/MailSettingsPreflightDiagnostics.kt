// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException

/** Local settings validation and credential selection, not a network login attempt.
 * Null indicates that no password was available for the selected endpoint.
 * Only typed diagnostics are recorded; values returned by the callback are never logged.
 */
internal fun <T : Any> diagnoseMailSettingsPreflight(
    account: MailAccountConfig,
    outgoing: Boolean,
    log: DiagnosticBuffer = AppDiagnostics.log,
    prepare: () -> T?
): T? {
    val port = when {
        outgoing -> account.smtpPort.toIntOrNull()
        account.imapHost.isNotBlank() -> account.imapPort.toIntOrNull()
        else -> account.pop3Port.toIntOrNull()
    }
    val protocol = when {
        outgoing && account.smtpStartTls -> DiagnosticProtocol.SMTP_STARTTLS
        outgoing -> DiagnosticProtocol.SMTP_TLS
        account.imapHost.isBlank() -> DiagnosticProtocol.POP3_TLS
        port == 143 -> DiagnosticProtocol.IMAP_STARTTLS
        else -> DiagnosticProtocol.IMAP_TLS
    }
    val auth = when {
        outgoing -> smtpDiagnosticAuth(account.smtpPasswordMode)
        account.imapHost.isBlank() -> DiagnosticAuth.POP_DEFAULT
        else -> imapDiagnosticAuth(account.imapPasswordMode)
    }
    val start = System.nanoTime()
    fun elapsed() = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(0)
    val stage = DiagnosticStage.APPLICATION
    log.record(DiagnosticLevel.VERBOSE, DiagnosticComponent.MAIL, protocol, stage,
        DiagnosticOutcome.START, auth, port)
    return try {
        val result = prepare()
        log.record(if (result == null) DiagnosticLevel.ERROR else DiagnosticLevel.DEBUG,
            DiagnosticComponent.MAIL, protocol, stage,
            if (result == null) DiagnosticOutcome.ERROR else DiagnosticOutcome.OK,
            auth, port, elapsed(), if (result == null) DiagnosticError.CONFIGURATION else null)
        result
    } catch (cancelled: CancellationException) {
        log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.MAIL, protocol, stage,
            DiagnosticOutcome.CANCELLED, auth, port, elapsed())
        throw cancelled
    } catch (failure: Exception) {
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.MAIL, protocol, stage,
            DiagnosticOutcome.ERROR, auth, port, elapsed(), diagnosticError(failure))
        throw failure
    }
}
