// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import com.sun.mail.smtp.SMTPMessage
import jakarta.mail.Session
import java.util.Properties
import org.junit.Assert.*
import org.junit.Test

class MailReceiptOptionsTest {
    private fun message() = SMTPMessage(Session.getInstance(Properties()))

    @Test fun noReceiptByDefault() {
        val msg = message()
        applyMailReceiptOptions(msg, "sender@example.org", MailReceiptOptions())
        assertNull(msg.getHeader("Disposition-Notification-To"))
        assertEquals(0, msg.notifyOptions)
    }

    @Test fun deliveryRequestsDsnWithoutReadReceipt() {
        val msg = message()
        applyMailReceiptOptions(msg, "sender@example.org", MailReceiptOptions(delivery = true))
        assertEquals(SMTPMessage.NOTIFY_SUCCESS or SMTPMessage.NOTIFY_FAILURE or SMTPMessage.NOTIFY_DELAY, msg.notifyOptions)
        assertEquals(SMTPMessage.RETURN_HDRS, msg.returnOption)
        assertNull(msg.getHeader("Disposition-Notification-To"))
    }

    @Test fun readReceiptDoesNotEnableDsn() {
        val msg = message()
        applyMailReceiptOptions(msg, "sender@example.org", MailReceiptOptions(read = true))
        assertEquals("sender@example.org", msg.getHeader("Disposition-Notification-To", null))
        assertEquals(0, msg.notifyOptions)
    }

    @Test fun bothOptionsCanBeRequestedTogether() {
        val msg = message()
        applyMailReceiptOptions(msg, "sender@example.org", MailReceiptOptions(delivery = true, read = true))
        assertEquals("sender@example.org", msg.getHeader("Disposition-Notification-To", null))
        assertTrue(msg.notifyOptions and SMTPMessage.NOTIFY_SUCCESS != 0)
    }

    @Test fun unsupportedDsnIsExplicitlyReported() {
        val text = MailSubmissionResult(false, true, true).summary()
        assertTrue(text.contains("nie obsługuje DSN"))
        assertTrue(text.contains("MDN"))
        assertTrue(text.contains("Nie jest to potwierdzenie"))
    }
}
