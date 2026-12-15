// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.Properties

/** POP3 uses implicit TLS on every configured port; never fall back to plaintext. */
internal fun pop3ConnectionProperties(port: Int): Properties {
    require(port in 1..65535) { "Nieprawidłowy port POP3." }
    return Properties().apply {
        setProperty("mail.pop3s.ssl.enable", "true")
        setProperty("mail.pop3s.ssl.checkserveridentity", "true")
        setProperty("mail.pop3s.connectiontimeout", "15000")
        setProperty("mail.pop3s.timeout", "20000")
        setProperty("mail.pop3s.writetimeout", "20000")
    }
}
