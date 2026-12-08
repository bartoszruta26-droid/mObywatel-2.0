// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import com.sun.mail.smtp.SMTPMessage
import jakarta.mail.internet.InternetAddress

internal data class MailReceiptOptions(val delivery: Boolean = false, val read: Boolean = false)
internal data class MailSubmissionResult(val deliveryRequested: Boolean, val deliveryUnsupported: Boolean, val readRequested: Boolean) {
    fun summary(): String = buildList {
        add("Serwer SMTP zaakceptował wiadomość.")
        if (deliveryRequested) add("Zażądano raportu dostarczenia (DSN).")
        if (deliveryUnsupported) add("Serwer SMTP nie obsługuje DSN; wysłano bez tego żądania.")
        if (readRequested) add("Dołączono prośbę o potwierdzenie odczytania (MDN).")
        add("Nie jest to potwierdzenie doręczenia ani odczytania.")
    }.joinToString(" ")
}

/** RFC 3461 requests delivery status via SMTP; RFC 8098 requests recipient disposition via MIME header. */
internal fun applyMailReceiptOptions(message: SMTPMessage, sender: String, options: MailReceiptOptions) {
    if (options.delivery) {
        message.setNotifyOptions(SMTPMessage.NOTIFY_SUCCESS or SMTPMessage.NOTIFY_FAILURE or SMTPMessage.NOTIFY_DELAY)
        message.setReturnOption(SMTPMessage.RETURN_HDRS)
    }
    if (options.read) {
        val address = InternetAddress(sender, true).apply { validate() }
        message.setHeader("Disposition-Notification-To", address.address)
    }
}
