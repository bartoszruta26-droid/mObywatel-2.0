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

    @Test fun nonPasswordOperationsAreNotMisclassifiedAsMissingCredentials() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        val cases = listOf(
            Triple(DiagnosticComponent.MOODLE, DiagnosticProtocol.HTTPS, DiagnosticStage.SERVICE_CHECK) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.JOOMLA, DiagnosticProtocol.HTTPS, DiagnosticStage.SERVICE_CHECK) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.NEXTCLOUD, DiagnosticProtocol.HTTPS, DiagnosticStage.SERVICE_CHECK) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.CARDDAV, DiagnosticProtocol.HTTPS, DiagnosticStage.SERVICE_CHECK) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.TOR, DiagnosticProtocol.SOCKS_HTTPS, DiagnosticStage.TOR_VERIFY) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.MAIL, DiagnosticProtocol.IMAP_TLS, DiagnosticStage.CAPABILITY_DISCOVERY) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.AI, DiagnosticProtocol.HTTPS, DiagnosticStage.AI_MODEL_DOWNLOAD) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.FINANCE, DiagnosticProtocol.HTTPS, DiagnosticStage.NBP_TRANSPORT) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.JSON_CATALOG, DiagnosticProtocol.LOCAL, DiagnosticStage.CATALOG_REVISION) to CommunicationAuthScope.NO_APP_CREDENTIALS,
            Triple(DiagnosticComponent.CHATGPT, DiagnosticProtocol.LOCAL, DiagnosticStage.APP_LAUNCH) to CommunicationAuthScope.EXTERNAL_SESSION_NOT_INSPECTED,
            Triple(DiagnosticComponent.QR_TRANSFER, DiagnosticProtocol.LOCAL, DiagnosticStage.QR_ENCODE) to CommunicationAuthScope.LOCAL_NO_REMOTE_LOGIN
        )
        for ((request, scope) in cases) {
            val (component, protocol, stage) = request
            log.record(DiagnosticLevel.DEBUG, component, protocol, stage, DiagnosticOutcome.OK)
            val event = log.state.value.events.last()
            assertEquals(scope, event.credentialAuthScope)
            assertNull(event.credentialIntegrity)
            assertNull(event.error)
        }
        assertFalse(log.report().contains("passwordPresent=false"))
        assertTrue(log.report().contains("credentialScope=EXTERNAL_SESSION_NOT_INSPECTED"))
    }

    @Test fun mutablePasswordRoundTripRecordsOnlyBooleanAndRejectsMismatch() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        val expected = " synthetic-Ż🔑 ".toCharArray()
        val stored = expected.copyOf()
        try {
            verifyStoredCommunicationPassword(DiagnosticComponent.TOR, expected, stored, log)
            val event = log.state.value.events.last()
            assertEquals(CommunicationAuthScope.APP_MANAGED_PASSWORD, event.credentialAuthScope)
            assertEquals(true, event.credentialIntegrity?.passwordMatchesStored)
            stored[0] = 'x'
            assertThrows(IllegalArgumentException::class.java) {
                verifyStoredCommunicationPassword(DiagnosticComponent.TOR, expected, stored, log)
            }
            assertEquals(false, log.state.value.events.last().credentialIntegrity?.passwordMatchesStored)
            assertFalse(log.report().contains("synthetic"))
        } finally {
            expected.fill(Char.MIN_VALUE)
            stored.fill(Char.MIN_VALUE)
        }
    }

    @Test fun explicitTransportScopeDoesNotImplyServerLoginSuccess() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        log.record(DiagnosticLevel.ERROR, DiagnosticComponent.NEXTCLOUD, DiagnosticProtocol.HTTPS,
            DiagnosticStage.HTTP_REQUEST, DiagnosticOutcome.ERROR, error = DiagnosticError.AUTHENTICATION,
            httpStatus = 401, credentialAuthScope = CommunicationAuthScope.APP_MANAGED_PASSWORD)
        val event = log.state.value.events.single()
        assertEquals(CommunicationAuthScope.APP_MANAGED_PASSWORD, event.credentialAuthScope)
        assertEquals(DiagnosticError.AUTHENTICATION, event.error)
        assertNull(event.credentialIntegrity)
    }
}
