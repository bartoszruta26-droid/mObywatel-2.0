// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BridgeWireEncoderTest {
    private val now = 1_000_050L
    private val request = BridgeRequest("1.0", "request-1", "session-1", "operation-1", "mobywatel",
        "health", 1_000_000, 1_060_000, emptyMap())
    private val receipt = BridgeReceipt("1.0", "request-1", "session-1", "operation-1", "mobywatel",
        "health", 1_000_020, BridgeResult.Health)
    private fun roundTrip(req: BridgeRequest, response: BridgeReceipt) {
        val bytes = requireNotNull(BridgeWireEncoder.receipt(response, req, now))
        assertEquals(response, BridgeWireCodec.decodeReceipt(bytes, req, now))
    }

    @Test fun healthRoundTrip() = roundTrip(request, receipt)
    @Test fun deniedRoundTrip() = roundTrip(request, receipt.copy(result = BridgeResult.Failure(BridgeError.DENIED)))
    @Test fun capabilitiesRoundTrip() = roundTrip(request.copy(command = "capabilities"),
        receipt.copy(command = "capabilities", result = BridgeResult.Capabilities))
    @Test fun wrongSessionNotEncoded() = assertNull(BridgeWireEncoder.receipt(receipt.copy(sessionId = "bad"), request, now))
    @Test fun wrongResultNotEncoded() = assertNull(BridgeWireEncoder.receipt(receipt.copy(result = BridgeResult.Capabilities), request, now))
    @Test fun futureReceiptNotEncoded() = assertNull(BridgeWireEncoder.receipt(receipt.copy(completedAtMs = now + 1), request, now))

    @Test fun currentEncodingAndDecodingRejectExpiredRequest() {
        val last = request.expiresAtMs - 1
        val bytes = requireNotNull(BridgeWireEncoder.liveReceipt(receipt, request, last))
        assertEquals(receipt, BridgeWireCodec.decodeLiveReceipt(bytes, request, last))
        assertNull(BridgeWireEncoder.liveReceipt(receipt, request, request.expiresAtMs))
        assertNull(BridgeWireCodec.decodeLiveReceipt(bytes, request, request.expiresAtMs))
        assertNotNull(BridgeWireEncoder.receipt(receipt, request, request.expiresAtMs))
        assertEquals(receipt, BridgeWireCodec.decodeReceipt(bytes, request, request.expiresAtMs))
    }

    @Test fun currentEncodingAndDecodingRejectFutureAndMismatchedReceipt() {
        val bytes = requireNotNull(BridgeWireEncoder.liveReceipt(receipt, request, now))
        assertNull(BridgeWireEncoder.liveReceipt(receipt, request, receipt.completedAtMs - 1))
        assertNull(BridgeWireCodec.decodeLiveReceipt(bytes, request, receipt.completedAtMs - 1))
        assertNull(BridgeWireCodec.decodeLiveReceipt(bytes, request.copy(sessionId = "other"), now))
    }

    @Test fun currentDeniedReceiptRemainsFailure() {
        val denied = receipt.copy(result = BridgeResult.Failure(BridgeError.DENIED))
        val bytes = requireNotNull(BridgeWireEncoder.liveReceipt(denied, request, now))
        assertEquals(denied, BridgeWireCodec.decodeLiveReceipt(bytes, request, now))
    }
}
