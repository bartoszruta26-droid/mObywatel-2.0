// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class HealthFileImportTest {
    private val bundle = """{"resourceType":"Bundle","type":"collection","entry":[{"resource":{"resourceType":"Patient","id":"synthetic-private"}}]}"""
    private val ref = HealthClassificationReference(HealthReferenceSystem.ICF, "synthetic", "TEST", "Przykład", "pl")
    @Test fun fhirOnlySummary() { val r = HealthFileImport.reviewFhir { bundle.byteInputStream() }; assertEquals(HealthFileStatus.AVAILABLE, r.status); assertEquals(1, r.review?.summary?.totalEntries); assertFalse(r.toString().contains("synthetic-private")) }
    @Test fun classificationRoundTrip() { val r = HealthFileImport.readClassification { ClassificationReferenceCodec.encode(ref).byteInputStream() }; assertEquals(ref, r.reference); assertEquals(HealthFileStatus.AVAILABLE, r.status) }
    @Test fun rejectFhirAsClassification() { assertEquals(HealthFileStatus.INVALID_DATA, HealthFileImport.readClassification { bundle.byteInputStream() }.status) }
    @Test fun fhirLimit() { assertEquals(HealthFileStatus.TOO_LARGE, HealthFileImport.reviewFhir { " ".repeat(500001).byteInputStream() }.status) }
    @Test fun classificationLimit() { assertEquals(HealthFileStatus.TOO_LARGE, HealthFileImport.readClassification { "ą".repeat(2049).byteInputStream() }.status) }
    @Test fun malformedUtf8() { assertEquals(HealthFileStatus.INVALID_DATA, HealthFileImport.reviewFhir { byteArrayOf(0xC3.toByte(), 0x28).inputStream() }.status) }
    @Test fun missingStream() { assertEquals(HealthFileStatus.READ_ERROR, HealthFileImport.reviewFhir { null }.status) }
    @Test fun permissionDenied() { assertEquals(HealthFileStatus.READ_ERROR, HealthFileImport.reviewFhir { throw SecurityException("test") }.status) }
    @Test fun ioError() { assertEquals(HealthFileStatus.READ_ERROR, HealthFileImport.reviewFhir { throw IOException("test") }.status) }
    @Test fun closesStream() { var closed = false; val input = object : ByteArrayInputStream(bundle.toByteArray()) { override fun close() { closed = true; super.close() } }; HealthFileImport.reviewFhir { input }; assertTrue(closed) }
}
