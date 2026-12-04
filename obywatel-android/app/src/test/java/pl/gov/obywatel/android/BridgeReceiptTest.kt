// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeReceiptTest {
    private val now = 1_000_000L
    private val request = BridgeRequest("1.0", "request-1", "session-1", "operation-1", "mobywatel",
        "health", now, now + 60_000, emptyMap())
    private val receipt = BridgeReceipt("1.0", "request-1", "session-1", "operation-1", "mobywatel",
        "health", now + 20, BridgeResult.Health)
    private fun matches(candidate: BridgeReceipt) = candidate.matches(request, now + 50)

    @Test fun matchingReceiptAccepted() = assertTrue(matches(receipt))
    @Test fun wrongVersionRejected() = assertFalse(matches(receipt.copy(protocolVersion = "2.0")))
    @Test fun wrongRequestRejected() = assertFalse(matches(receipt.copy(requestId = "request-2")))
    @Test fun wrongSessionRejected() = assertFalse(matches(receipt.copy(sessionId = "session-2")))
    @Test fun wrongOperationRejected() = assertFalse(matches(receipt.copy(operationKey = "operation-2")))
    @Test fun wrongTargetRejected() = assertFalse(matches(receipt.copy(target = "other")))
    @Test fun wrongCommandRejected() = assertFalse(matches(receipt.copy(command = "capabilities")))
    @Test fun incompatibleResultRejected() = assertFalse(matches(receipt.copy(result = BridgeResult.Capabilities)))
    @Test fun earlyReceiptRejected() = assertFalse(matches(receipt.copy(completedAtMs = now - 1)))
    @Test fun futureReceiptRejected() = assertFalse(matches(receipt.copy(completedAtMs = now + 100)))
    @Test fun expiredRequestRejected() = assertFalse(matches(receipt.copy(completedAtMs = now + 60_000)))
    @Test fun explicitFailureCanCorrelateWithoutSuccess() =
        assertTrue(matches(receipt.copy(result = BridgeResult.Failure(BridgeError.DENIED))))
}
