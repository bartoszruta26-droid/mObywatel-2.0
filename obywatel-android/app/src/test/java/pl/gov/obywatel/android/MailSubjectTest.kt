// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailSubjectTest {
    @Test fun decodesEncodedWords() {
        assertEquals("Cześć", decodedMailSubject("=?UTF-8?Q?Cze=C5=9B=C4=87?="))
        assertEquals("Test", decodedMailSubject("=?UTF-8?B?VGVzdA==?="))
        assertEquals("Re: Test", decodedMailSubject("Re: =?UTF-8?B?VGVzdA==?="))
        assertEquals("Zażółć", decodedMailSubject("Zażółć"))
        assertEquals("", decodedMailSubject(null))
        assertTrue(decodedMailSubject("=?UTF-8?B?VGVzdA==?=\r\n =?UTF-8?B?VGVzdA==?=").contains("TestTest"))
    }
}
