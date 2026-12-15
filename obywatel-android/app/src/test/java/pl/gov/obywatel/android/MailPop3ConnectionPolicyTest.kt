// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailPop3ConnectionPolicyTest {
    @Test fun allSupportedPortsRequireImplicitTlsAndServerIdentity() {
        for (port in listOf(1, 110, 995, 1995, 65535)) {
            val props = pop3ConnectionProperties(port)
            assertEquals("true", props.getProperty("mail.pop3s.ssl.enable"))
            assertEquals("true", props.getProperty("mail.pop3s.ssl.checkserveridentity"))
            assertNull(props.getProperty("mail.pop3s.ssl.trust"))
            assertNull(props.getProperty("mail.pop3s.auth.mechanisms"))
            assertTrue(props.stringPropertyNames().all { it.startsWith("mail.pop3s.") })
        }
    }

    @Test fun invalidPortsAreRejected() {
        for (port in listOf(Int.MIN_VALUE, -1, 0, 65536, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) {
                pop3ConnectionProperties(port)
            }
        }
    }

    @Test fun timeoutsRemainBoundedAndConfigurationIsIndependent() {
        val first = pop3ConnectionProperties(995)
        assertEquals("15000", first.getProperty("mail.pop3s.connectiontimeout"))
        assertEquals("20000", first.getProperty("mail.pop3s.timeout"))
        assertEquals("20000", first.getProperty("mail.pop3s.writetimeout"))
        first.setProperty("mail.pop3s.ssl.enable", "false")
        assertEquals("true", pop3ConnectionProperties(995).getProperty("mail.pop3s.ssl.enable"))
    }
}
