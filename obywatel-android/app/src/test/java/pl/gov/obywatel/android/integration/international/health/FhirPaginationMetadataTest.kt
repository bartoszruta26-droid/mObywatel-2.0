// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.junit.Assert.*
import org.junit.Test

class FhirPaginationMetadataTest {
    @Test fun totalIsNotLocalCount() { val r = FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"searchset","total":500,"entry":[{"resource":{"resourceType":"Patient"}}]}"""); assertEquals(500L, r.reportedTotal); assertEquals(1, r.summary?.totalEntries) }
    @Test fun nextIsBooleanOnly() { val r = FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"searchset","link":[{"relation":"next","url":"https://example.invalid/synthetic"}]}"""); assertTrue(r.hasNextPage); assertFalse(r.toString().contains("example.invalid")) }
    @Test fun absentTotalUnknown() { val r = FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"searchset"}"""); assertNull(r.reportedTotal); assertFalse(r.hasNextPage) }
    @Test fun invalidTotalRejected() { assertEquals(FhirReviewStatus.INVALID_STRUCTURE, FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"searchset","total":-1}""").status) }
    @Test fun stringTotalRejected() { assertEquals(FhirReviewStatus.INVALID_STRUCTURE, FhirLocalReview.inspect("""{"resourceType":"Bundle","type":"searchset","total":"1"}""").status) }
}
