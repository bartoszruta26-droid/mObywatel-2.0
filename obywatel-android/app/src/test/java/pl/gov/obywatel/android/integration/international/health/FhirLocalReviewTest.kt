// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.junit.Assert.*
import org.junit.Test

class FhirLocalReviewTest {
    @Test fun collection() { val r = FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"collection","entry":[{"resource":{"resourceType":"Patient","id":"synthetic-private"}}]}"""); assertEquals(FhirReviewStatus.PREVIEW_AVAILABLE, r.status); assertEquals(mapOf("Patient" to 1), r.summary?.counts); assertFalse(r.toString().contains("synthetic-private")) }
    @Test fun searchSet() { assertEquals(FhirReviewStatus.PREVIEW_AVAILABLE, FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"searchset"}""").status) }
    @Test fun transactionRefused() { assertEquals(FhirReviewStatus.UNSUPPORTED_BUNDLE_TYPE, FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"transaction"}""").status) }
    @Test fun documentRefused() { assertEquals(FhirReviewStatus.UNSUPPORTED_BUNDLE_TYPE, FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"document"}""").status) }
    @Test fun requestEntryRefused() { assertEquals(FhirReviewStatus.UNSUPPORTED_BUNDLE_TYPE, FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"collection","entry":[{"request":{},"resource":{"resourceType":"Patient"}}]}""").status) }
    @Test fun malformed() { assertEquals(FhirReviewStatus.INVALID_STRUCTURE, FhirLocalReview.inspect("{").status) }
    @Test fun invalidRoot() { assertEquals(FhirReviewStatus.INVALID_STRUCTURE, FhirLocalReview.inspect("""{"resourceType":"Patient"}""").status) }
    @Test fun unsupportedResource() { val r = FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"collection","entry":[{"resource":{"resourceType":"Practitioner"}}]}"""); assertEquals(FhirReviewStatus.UNSUPPORTED_RESOURCE, r.status); assertNull(r.summary) }
    @Test fun oversized() { assertEquals(FhirReviewStatus.TOO_LARGE, FhirLocalReview.inspect(" ".repeat(500001)).status) }
    @Test fun emptyArray() { assertEquals(0, FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"collection","entry":[]}""").summary?.totalEntries) }
}
