// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.junit.Assert.*
import org.junit.Test

class IntegrationSandboxExamplesTest {
    @Test fun genieFixture() { val result = IntegrationSandboxExamples.run(ExternalService.GENIE, true, true) as LocalSandboxOutcome.Answer; assertFalse(result.preview.verified); assertEquals("fixture:genie:1", result.preview.sources.single().reference) }
    @Test fun govstackFixture() { val result = IntegrationSandboxExamples.run(ExternalService.GOVSTACK, true, true) as LocalSandboxOutcome.Catalogue; assertEquals("demo-catalogue", result.preview.entries.single().id) }
    @Test fun disabled() { assertEquals(LocalSandboxOutcome.Refused(IntegrationDecision.DISABLED), IntegrationSandboxExamples.run(ExternalService.GENIE, false, true)) }
    @Test fun consentRequired() { assertEquals(LocalSandboxOutcome.Refused(IntegrationDecision.CONSENT_REQUIRED), IntegrationSandboxExamples.run(ExternalService.GOVSTACK, true, false)) }
    @Test fun injiNotImplemented() { assertEquals(LocalSandboxOutcome.NotImplemented, IntegrationSandboxExamples.run(ExternalService.INJI, true, true)) }
    @Test fun gdHcnRestricted() { assertEquals(LocalSandboxOutcome.Refused(IntegrationDecision.RESTRICTED), IntegrationSandboxExamples.run(ExternalService.WHO_GDHCN, true, true)) }
    @Test fun unDigitalIdRestricted() { assertEquals(LocalSandboxOutcome.Refused(IntegrationDecision.RESTRICTED), IntegrationSandboxExamples.run(ExternalService.UN_DIGITAL_ID, true, true)) }
}
