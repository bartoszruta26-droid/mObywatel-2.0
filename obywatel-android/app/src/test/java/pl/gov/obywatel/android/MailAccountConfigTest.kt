// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailAccountConfigTest {
    private val config = MailAccountConfig(address = " user@example.org ", pop3Host = "pop.example.org", smtpHost = "smtp.example.org")
    @Test fun defaultsAndLoginAreValidated() {
        val valid = config.validated()
        assertEquals("user@example.org", valid.address)
        assertEquals(valid.address, valid.login)
        assertEquals("995", valid.pop3Port)
        assertEquals("465", valid.smtpPort)
        assertFalse(valid.smtpStartTls)
    }
    @Test fun invalidSettingsAreRejected() {
        assertTrue(runCatching { config.copy(address = "invalid").validated() }.isFailure)
        assertTrue(runCatching { config.copy(pop3Port = "65536").validated() }.isFailure)
        assertTrue(runCatching { config.copy(smtpPort = "").validated() }.isFailure)
        assertTrue(runCatching { config.copy(pop3Host = "https://pop.example.org").validated() }.isFailure)
    }
}
