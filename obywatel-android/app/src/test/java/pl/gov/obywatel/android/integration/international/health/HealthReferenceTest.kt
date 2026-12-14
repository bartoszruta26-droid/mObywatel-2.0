// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.junit.Assert.*
import org.junit.Test

class HealthReferenceTest {
    @Test fun officialSourcesUseHttps() { HealthReferenceSystem.values().forEach { assertTrue(it.officialUrl.startsWith("https://")) } }
    @Test fun icdMetadataPreserved() { val ref = HealthClassificationReference(HealthReferenceSystem.ICD11, "test-release", "TEST", "Original test label", "en"); assertEquals("Original test label", ref.originalLabel); assertEquals("test-release", ref.release) }
    @Test fun icfMetadataPreserved() { assertEquals("pl", HealthClassificationReference(HealthReferenceSystem.ICF, "test", "b000", "test", "pl").language) }
    @Test(expected = IllegalArgumentException::class) fun blankCodeRejected() { HealthClassificationReference(HealthReferenceSystem.ICD11, "test", "", "label", "en") }
    @Test(expected = IllegalArgumentException::class) fun wrongSystemRejected() { HealthClassificationReference(HealthReferenceSystem.GDHCN, "test", "code", "label", "en") }
    @Test fun fhirCountsWithoutPersonalData() {
        val raw = """{"resourceType":"Bundle","type":"collection","entry":[{"resource":{"resourceType":"Patient","id":"synthetic"}},{"resource":{"resourceType":"Observation"}},{"resource":{"resourceType":"Observation"}}]}"""
        val summary = requireNotNull(FhirBundlePreview.summarize(raw))
        assertEquals(3, summary.totalEntries); assertEquals(mapOf("Patient" to 1, "Observation" to 2), summary.counts)
        assertFalse(summary.toString().contains("synthetic"))
    }
    @Test fun emptyBundle() { assertEquals(0, FhirBundlePreview.summarize("""{"resourceType":"Bundle","type":"collection"}""")?.totalEntries) }
    @Test fun malformedJsonRejected() { assertNull(FhirBundlePreview.summarize("{")) }
    @Test fun unsupportedResourceRejected() { assertNull(FhirBundlePreview.summarize("""{"resourceType":"Bundle","type":"collection","entry":[{"resource":{"resourceType":"Unknown"}}]}""")) }
    @Test fun oversizedInputRejected() { assertNull(FhirBundlePreview.summarize(" ".repeat(500001))) }
}
