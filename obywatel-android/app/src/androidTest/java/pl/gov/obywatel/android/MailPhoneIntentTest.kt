// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test

class MailPhoneIntentTest {
    @Test fun onlyOrdinaryDistinctNumbersAreOffered() {
        val card = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Test\r\nN:Test;;;;\r\n" +
            "TEL:+48 123-456-789\r\nTEL:+48123456789\r\nTEL:*123#\r\nTEL:123,456\r\nEND:VCARD\r\n"
        assertEquals(listOf("+48123456789"), mailPhoneNumbers(card))
    }

    @Test fun actionsOnlyOpenEditors() {
        val number = "+48123456789"
        val dial = mailPhoneIntent(number, false)
        val sms = mailPhoneIntent(number, true)
        assertEquals(Intent.ACTION_DIAL, dial.action)
        assertEquals("tel", dial.scheme)
        assertEquals(Intent.ACTION_SENDTO, sms.action)
        assertEquals("smsto", sms.scheme)
        for (intent in listOf(dial, sms)) {
            assertEquals(number, intent.data!!.schemeSpecificPart)
            assertNull(intent.extras)
        }
        assertTrue(runCatching { mailPhoneIntent("123?body=test", true) }.isFailure)
    }
}
