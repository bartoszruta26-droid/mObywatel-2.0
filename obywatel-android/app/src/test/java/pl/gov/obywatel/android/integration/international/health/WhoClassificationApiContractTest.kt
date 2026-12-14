// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.junit.Assert.*
import org.junit.Test

class WhoClassificationApiContractTest {
    @Test fun mmsEndpoint() { val r = requireNotNull(WhoReleaseRequest.create(HealthReferenceSystem.ICD11, "2026-01", "en")); assertEquals("https://id.who.int/icd/release/11/2026-01/mms", r.endpoint.toString()) }
    @Test fun icfEndpoint() { val r = requireNotNull(WhoReleaseRequest.create(HealthReferenceSystem.ICF, "2026-01", "fr")); assertEquals("https://id.who.int/icd/release/11/2026-01/icf", r.endpoint.toString()) }
    @Test fun requiredHeaders() { val r = requireNotNull(WhoReleaseRequest.create(HealthReferenceSystem.ICF, "2026-01", " EN ")); assertEquals(mapOf("API-Version" to "v2", "Accept" to "application/json", "Accept-Language" to "en"), r.headers); assertFalse(r.headers.containsKey("Authorization")) }
    @Test fun rejectMalformedRelease() { assertNull(WhoReleaseRequest.create(HealthReferenceSystem.ICD11, "2026-13", "en")) }
    @Test fun rejectPathInput() { assertNull(WhoReleaseRequest.create(HealthReferenceSystem.ICD11, "../2026-01", "en")) }
    @Test fun rejectHeaderInput() { assertNull(WhoReleaseRequest.create(HealthReferenceSystem.ICD11, "2026-01", "en\r\nX:1")) }
    @Test fun rejectOtherSystem() { assertNull(WhoReleaseRequest.create(HealthReferenceSystem.FHIR_R4, "2026-01", "en")) }
    @Test fun noPolishInSnapshot() { assertFalse("pl" in Who2026ReleaseLanguages.published(HealthReferenceSystem.ICD11)); assertFalse("pl" in Who2026ReleaseLanguages.published(HealthReferenceSystem.ICF)) }
    @Test fun germanPrereleaseSeparate() { assertEquals(listOf("de"), Who2026ReleaseLanguages.prerelease(HealthReferenceSystem.ICD11)); assertFalse("de" in Who2026ReleaseLanguages.published(HealthReferenceSystem.ICD11)) }
    @Test fun icfHasUkrainian() { assertTrue("uk" in Who2026ReleaseLanguages.published(HealthReferenceSystem.ICF)) }
}
