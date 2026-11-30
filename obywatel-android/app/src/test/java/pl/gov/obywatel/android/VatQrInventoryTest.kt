// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VatQrInventoryTest {
    @Test
    fun qrPayloadRoundTripsOpaqueItemAndToken() {
        assertEquals(
            "item-123" to "token-456",
            VatQrInventory.parseQrPayload("OBYWATEL-VATQR:1:item-123:token-456")
        )
    }

    @Test
    fun unsupportedQrPayloadIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            VatQrInventory.parseQrPayload("https://example.invalid/item/123")
        }
    }

    @Test
    fun csvAndReceiptReportIncludeOptionalCustomsAndEvidenceFields() {
        val item = VatQrItem(
            consignmentId = "bag-2026-01",
            invoiceNumber = "FV/42",
            description = "Apteczka",
            quantity = "2",
            declaredDestination = "Placówka odbiorcy",
            finalRecipient = "Szpital",
            mrn = "26PL12345678901234",
            cnHsCode = "30065000",
            massGrossKg = "12.5",
            dispatchPlace = "Warszawa",
            dispatchDate = "2026-11-30",
            evidenceIssuer = "Przewoźnik",
            issuerAuthority = "Oświadczenie przewożącego",
            sourceDocumentReference = "source.pdf",
            sourceDocumentSha256 = "abc123",
            sourceVerificationStatus = "zweryfikowany",
            evidenceClassification = "doręczenie"
        )
        val csv = VatQrInventory.exportCsv(listOf(item))
        assertTrue(csv.contains("mrn"))
        assertTrue(csv.contains("26PL12345678901234"))
        assertTrue(csv.contains("abc123"))
        val report = VatQrInventory.receiptReport(listOf(item), "Szpital")
        assertTrue(report.contains("sourceDocumentSha256"))
        assertTrue(report.contains("evidenceClassification"))
        assertTrue(report.contains("30065000"))
    }

    @Test
    fun exportCsvEscapesCommasAndQuotes() {
        val item = VatQrItem(
            itemId = "item-1",
            consignmentId = "shipment-1",
            invoiceNumber = "FV/1",
            description = "Materiał, \"sterylny\"",
            quantity = "2",
            declaredDestination = "Państwo Aria",
            finalRecipient = "Odbiorca"
        )
        val csv = VatQrInventory.exportCsv(listOf(item))
        assertTrue(csv.contains("\"Materiał, \"\"sterylny\"\"\""))
    }
}
