// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.junit.Assert.*
import org.junit.Test

class ExternalIntegrationPolicyTest {
    private val ready = SandboxRequest(ExternalService.GENIE, enabled = true, explicitConsent = true, reviewedContract = true)
    @Test fun defaultDisabled() { assertEquals(IntegrationDecision.DISABLED, ExternalIntegrationPolicy.evaluate(SandboxRequest(ExternalService.GENIE))) }
    @Test fun consentRequired() { assertEquals(IntegrationDecision.CONSENT_REQUIRED, ExternalIntegrationPolicy.evaluate(ready.copy(explicitConsent = false))) }
    @Test fun contractRequired() { assertEquals(IntegrationDecision.CONTRACT_NOT_READY, ExternalIntegrationPolicy.evaluate(ready.copy(reviewedContract = false))) }
    @Test fun publicSandbox() { assertEquals(IntegrationDecision.SANDBOX_ONLY, ExternalIntegrationPolicy.evaluate(ready.copy(dataKind = ExternalDataKind.PUBLIC))) }
    @Test fun syntheticSandbox() { assertEquals(IntegrationDecision.SANDBOX_ONLY, ExternalIntegrationPolicy.evaluate(ready)) }
    @Test fun personalDataBlocked() { assertEquals(IntegrationDecision.DATA_NOT_ALLOWED, ExternalIntegrationPolicy.evaluate(ready.copy(dataKind = ExternalDataKind.PERSONAL))) }
    @Test fun healthDataBlocked() { assertEquals(IntegrationDecision.DATA_NOT_ALLOWED, ExternalIntegrationPolicy.evaluate(ready.copy(dataKind = ExternalDataKind.HEALTH))) }
    @Test fun credentialAndSecretBlocked() { listOf(ExternalDataKind.CREDENTIAL, ExternalDataKind.SECRET).forEach { assertEquals(IntegrationDecision.DATA_NOT_ALLOWED, ExternalIntegrationPolicy.evaluate(ready.copy(dataKind = it))) } }
    @Test fun unDigitalIdRemainsRestricted() { assertEquals(IntegrationDecision.RESTRICTED, ExternalIntegrationPolicy.evaluate(ready.copy(service = ExternalService.UN_DIGITAL_ID))) }
    @Test fun gdhcnRemainsRestricted() { assertEquals(IntegrationDecision.RESTRICTED, ExternalIntegrationPolicy.evaluate(ready.copy(service = ExternalService.WHO_GDHCN))) }
}
