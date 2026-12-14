// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class CommunicationApiCredentialTest {
    @Test fun tokenKindsPreserveExactValuesAndNeverReportContents() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        val value = "synthetic-token-fixture_Aa09-._"
        for (service in CommunicationApiService.entries) {
            assertSame(value, verifyCommunicationToken(service.component, service.kind,
                value, input = value, stored = value, log = log))
            val event = log.state.value.events.last()
            assertEquals(CommunicationAuthScope.APP_MANAGED_TOKEN, event.credentialAuthScope)
            assertEquals(service.kind, event.credentialIntegrity?.kind)
            assertEquals(true, event.credentialIntegrity?.passwordMatchesStored)
        }
        assertTrue(log.report().contains("credentialKind=API_TOKEN"))
        assertTrue(log.report().contains("credentialKind=API_KEY"))
        assertTrue(log.report().contains("credentialMatchesStored=true"))
        assertFalse(log.report().contains(value))
    }

    @Test fun missingOrAlteredTokenFailsLocally() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        for (value in listOf(null, "", "different-fixture")) {
            assertThrows(IllegalArgumentException::class.java) {
                verifyCommunicationToken(DiagnosticComponent.MOODLE, CommunicationCredentialKind.API_TOKEN,
                    value, input = "synthetic-fixture", log = log)
            }
            assertEquals(DiagnosticError.CONFIGURATION, log.state.value.events.last().error)
        }
        assertFalse(log.report().contains("synthetic-fixture"))
        assertFalse(log.report().contains("different-fixture"))
    }

    @Test fun serviceEndpointIsExactAndNoCredentialAppearsInStringRepresentation() {
        val value = "synthetic-fixture"
        val profile = CommunicationApiProfile(CommunicationApiService.JOOMLA,
            "https://example.invalid/api/", value)
        assertSame(value, profile.secret)
        assertTrue(profile.matchesEndpoint("https://example.invalid/api/"))
        assertFalse(profile.matchesEndpoint("https://example.invalid/another/"))
        assertFalse(profile.matchesEndpoint("https://other.invalid/api/"))
        assertFalse(profile.matchesEndpoint("https://example.invalid:8443/api/"))
        assertFalse(profile.toString().contains(value))
        assertFalse(profile.toString().contains("example.invalid"))
    }

    @Test fun rejectsUnsafeEndpointsAndMalformedTokensWithoutRepairingThem() {
        for (endpoint in listOf("http://example.invalid/", "https://user@example.invalid/",
            "https://example.invalid/?key=synthetic", "https://example.invalid/#fragment")) {
            assertThrows(IllegalArgumentException::class.java) {
                CommunicationApiProfile(CommunicationApiService.AI, endpoint, "fixture")
            }
        }
        for (secret in listOf("", " fixture", "fixture ", "a b", "a\nb", "x".repeat(8193))) {
            assertThrows(IllegalArgumentException::class.java) { requireCommunicationApiSecret(secret) }
        }
    }

    @Test fun oauthKindsRemainDistinctAndUnauthenticatedChecksRemainSeparate() {
        val log = DiagnosticBuffer().also { it.setLevel(DiagnosticLevel.DEBUG) }
        for (kind in listOf(CommunicationCredentialKind.OAUTH_ACCESS_TOKEN,
            CommunicationCredentialKind.OAUTH_REFRESH_TOKEN)) {
            verifyCommunicationToken(DiagnosticComponent.MAIL, kind, "fixture", log = log)
            assertEquals(kind, log.state.value.events.last().credentialIntegrity?.kind)
        }
        assertEquals(CommunicationAuthScope.NO_APP_CREDENTIALS,
            communicationAuthScope(DiagnosticComponent.MOODLE, DiagnosticProtocol.HTTPS,
                DiagnosticStage.SERVICE_CHECK))
    }
}
