// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.Properties

/** Port 143 uses mandatory STARTTLS; other ports use TLS from connection start. */
internal fun imapProtocol(port: Int): String = if (port == 143) "imap" else "imaps"

internal enum class ImapPasswordMode(val label: String) {
    AUTO("Automatycznie (zwykłe hasło)"),
    LOGIN_COMPATIBILITY("LOGIN — dla znaków spoza ASCII użyj PLAIN"),
    PLAIN("PLAIN — preferowany mechanizm");

    companion object {
        fun fromStored(value: String?): ImapPasswordMode =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}

// Jakarta Mail 2.0.1 falls back to the IMAP LOGIN command when AUTH=LOGIN
// is absent. Its Argument.writeString narrows each UTF-16 unit to one byte.
internal fun MailAccountConfig.imapModeForCredentials(password: String): ImapPasswordMode {
    if (imapPasswordMode != ImapPasswordMode.LOGIN_COMPATIBILITY) return imapPasswordMode
    val user = login.ifBlank { address }
    return if (user.any { it.code > 127 } || password.any { it.code > 127 })
        ImapPasswordMode.PLAIN else imapPasswordMode
}

internal fun imapConnectionProperties(port: Int, passwordMode: ImapPasswordMode = ImapPasswordMode.AUTO): Properties {
    require(port in 1..65535)
    val protocol = imapProtocol(port)
    val startTls = protocol == "imap"
    return Properties().apply {
        setProperty("mail.$protocol.ssl.enable", (!startTls).toString())
        setProperty("mail.$protocol.ssl.checkserveridentity", "true")
        setProperty("mail.$protocol.starttls.enable", startTls.toString())
        setProperty("mail.$protocol.starttls.required", startTls.toString())
        setProperty("mail.$protocol.connectiontimeout", "15000")
        setProperty("mail.$protocol.timeout", "20000")
        setProperty("mail.$protocol.writetimeout", "20000")
        setProperty("mail.$protocol.peek", "true")
        setProperty("mail.$protocol.partialfetch", "true")
        // A user-selected compatibility mode, not a retry after authentication failure.
        // Jakarta Mail may use the standard IMAP LOGIN command when AUTHENTICATE LOGIN
        // is not advertised. TLS and server identity checks are unchanged.
        when (passwordMode) {
            ImapPasswordMode.AUTO -> Unit
            ImapPasswordMode.LOGIN_COMPATIBILITY -> setProperty("mail.$protocol.auth.mechanisms", "LOGIN")
            ImapPasswordMode.PLAIN -> setProperty("mail.$protocol.auth.mechanisms", "PLAIN")
        }
    }
}

/** Fixed, user-facing diagnostics; never display server responses or credentials. */
internal fun incomingMailFailureMessage(failure: Throwable): String {
    val causes = generateSequence(failure) { it.cause }.take(12).toList()
    return when {
        causes.any { it is javax.net.ssl.SSLException || it is java.security.cert.CertificateException } ->
            "Nie można potwierdzić bezpiecznego połączenia TLS. Sprawdź nazwę serwera i certyfikat."
        causes.any { it is java.net.UnknownHostException } ->
            "Nie znaleziono serwera poczty. Sprawdź nazwę hosta i DNS."
        causes.any { it is java.net.SocketTimeoutException } ->
            "Serwer poczty nie odpowiedział na czas. Sprawdź połączenie i port."
        causes.any { it is java.net.NoRouteToHostException } ->
            "Brak trasy sieciowej do serwera poczty. Sprawdź połączenie z siecią."
        causes.any { it is java.net.ConnectException } ->
            "Nie można połączyć się z serwerem poczty. Sprawdź host, port i dostępność sieci."
        causes.any { it is java.io.EOFException } ->
            "Serwer poczty zakończył połączenie przed ukończeniem operacji. Sprawdź ustawienia i dostępność serwera."
        causes.any { it is java.net.SocketException } ->
            "Połączenie sieciowe z serwerem poczty zostało przerwane. Sprawdź dostępność sieci i serwera."
        causes.any { it is jakarta.mail.AuthenticationFailedException } ->
            "Serwer odrzucił logowanie. Sprawdź, czy włączono dostęp IMAP/POP, pełny login, hasło aplikacji lub wymagania OAuth. Nie ponawiaj wielokrotnie tej samej próby."
        causes.any { it is IllegalArgumentException } ->
            "Niepoprawne ustawienia konta lub niedostępna skrzynka. Sprawdź serwer, port i hasło."
        else -> "Nie ukończono połączenia lub synchronizacji. Sprawdź konfigurację serwera i wolne miejsce."
    }
}
