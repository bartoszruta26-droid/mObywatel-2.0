// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.junit.Assert.*
import org.junit.Test

class IntegrationCapabilitiesTest {
    @Test fun everyServiceListed() { assertEquals(ExternalService.values().toSet(), IntegrationCapabilities.all().map { it.service }.toSet()) }
    @Test fun noDuplicateServices() { val list = IntegrationCapabilities.all(); assertEquals(list.size, list.map { it.service }.distinct().size) }
    @Test fun restrictedOnlyDocumentation() { IntegrationCapabilities.all().filter { it.service.requiresInstitutionalAccess }.forEach { assertEquals(CapabilityAvailability.DOCUMENTATION_ONLY, it.availability) } }
    @Test fun injiNoPrototypeClaim() { assertEquals(CapabilityAvailability.DOCUMENTATION_ONLY, IntegrationCapabilities.describe(ExternalService.INJI).availability) }
    @Test fun onlyTwoSandboxes() { assertEquals(setOf(ExternalService.GENIE, ExternalService.GOVSTACK), IntegrationCapabilities.all().filter { it.availability == CapabilityAvailability.OFFLINE_SANDBOX }.map { it.service }.toSet()) }
    @Test fun officialDocumentationHttps() { IntegrationCapabilities.all().forEach { assertTrue(it.source.startsWith("https://")); assertTrue(it.description.isNotBlank()) } }
}
