// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Single boundary for password-based mail transport. The provider receives exactly
 * the supplied password; no trim, normalization, encoding or logging is applied.
 * Empty input is rejected before the connection callback is invoked.
 */
internal fun <T> withExactMailCredentials(
    account: MailAccountConfig,
    password: String,
    protocol: DiagnosticProtocol? = null,
    connect: (login: String, password: String) -> T
): T {
    require(password.isNotEmpty()) { "Uzupełnij hasło poczty." }
    val login = account.login.ifBlank { account.address }
    require(login.isNotBlank()) { "Uzupełnij login poczty." }
    val exact = protocol?.let { verifyCommunicationPassword(DiagnosticComponent.MAIL, it, password) } ?: password
    return connect(login, exact)
}
