// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.junit.Assert.*
import org.junit.Test

class GovStackCatalogPreviewTest {
    private val request = SandboxRequest(ExternalService.GOVSTACK, enabled = true, explicitConsent = true, reviewedContract = true)
    private val raw = """{"fixtureVersion":1,"synthetic":true,"services":[{"id":"demo","title":"Test","description":"Synthetic example"}]}"""
    @Test fun validFixture() { assertEquals("demo", GovStackCatalogPreview.decode(raw, request)?.entries?.single()?.id) }
    @Test fun disabled() { assertNull(GovStackCatalogPreview.decode(raw, request.copy(enabled = false))) }
    @Test fun consentRequired() { assertNull(GovStackCatalogPreview.decode(raw, request.copy(explicitConsent = false))) }
    @Test fun wrongService() { assertNull(GovStackCatalogPreview.decode(raw, request.copy(service = ExternalService.GENIE))) }
    @Test fun publicNotSynthetic() { assertNull(GovStackCatalogPreview.decode(raw, request.copy(dataKind = ExternalDataKind.PUBLIC))) }
    @Test fun wrongVersion() { assertNull(GovStackCatalogPreview.decode(raw.replace("Version\":1", "Version\":2"), request)) }
    @Test fun invalidJson() { assertNull(GovStackCatalogPreview.decode("{", request)) }
    @Test fun invalidId() { assertNull(GovStackCatalogPreview.decode(raw.replace("demo", "../demo"), request)) }
    @Test fun noSyntheticMarker() { assertNull(GovStackCatalogPreview.decode(raw.replace("true", "false"), request)) }
    @Test fun oversized() { assertNull(GovStackCatalogPreview.decode(" ".repeat(100001), request)) }
}
