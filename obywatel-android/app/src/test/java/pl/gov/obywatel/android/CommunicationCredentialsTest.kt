// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class CommunicationCredentialsTest {
    @Test fun preservesExactCharactersAndUsesSavedValueOnlyForEmptyInput() {
        for (fixture in listOf(" synthetic Żółć ! @ # ", "  ", "🔑e\u0301", "x".repeat(1025))) {
            assertSame(fixture, selectedCommunicationPassword(fixture) { error("must not read stored credentials") })
        }
        assertEquals(" saved fixture ", selectedCommunicationPassword("") { " saved fixture " })
        assertEquals("", selectedCommunicationPassword("") { null })
    }

    @Test fun typedDiagnosticsContainOnlyComparisonResults() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        val secret = " synthetic-secret-fixture 🔑 "
        for (component in listOf(DiagnosticComponent.MAIL, DiagnosticComponent.NEXTCLOUD, DiagnosticComponent.CARDDAV)) {
            assertSame(secret, verifyCommunicationPassword(component, DiagnosticProtocol.HTTPS,
                secret, input = secret, stored = secret, log = log))
            val event = log.state.value.events.last()
            assertEquals(component, event.component)
            assertEquals(CommunicationCredentialIntegrity(true, true, true), event.credentialIntegrity)
        }
        assertTrue(log.report().contains("passwordPresent=true passwordMatchesInput=true passwordMatchesStored=true"))
        assertFalse(log.report().contains("synthetic-secret-fixture"))
        assertFalse(log.report().contains("🔑"))
    }

    @Test fun missingOrChangedCredentialIsRejectedBeforeTransport() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        for (actual in listOf(null, "", "changed")) {
            assertThrows(IllegalArgumentException::class.java) {
                verifyCommunicationPassword(DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS,
                    actual, input = "original-fixture", log = log)
            }
            val event = log.state.value.events.last()
            assertEquals(DiagnosticError.CONFIGURATION, event.error)
            assertEquals(false, event.credentialIntegrity?.passwordMatchesInput)
        }
        assertThrows(IllegalArgumentException::class.java) {
            verifyCommunicationPassword(DiagnosticComponent.NEXTCLOUD, DiagnosticProtocol.HTTPS,
                "original-fixture", stored = "", log = log)
        }
        assertEquals(false, log.state.value.events.last().credentialIntegrity?.passwordMatchesStored)
        assertFalse(log.report().contains("original-fixture"))
        assertFalse(log.report().contains("changed"))
    }

    @Test fun absentReferenceIsNotReportedAsSuccessfulComparison() {
        assertEquals(CommunicationCredentialIntegrity(true, null, null), credentialIntegrity("fixture"))
        assertEquals("passwordPresent=true", credentialIntegrity("fixture").reportFields())
    }
}
