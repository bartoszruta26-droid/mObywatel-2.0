// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BridgeLiveReceiptTest {
    private val request = BridgeRequest("1.0", "request-1", "session-1", "op-1",
        "mobywatel", "health", 1000, 2000, emptyMap())
    private val receipt = BridgeReceipt("1.0", "request-1", "session-1", "op-1",
        "mobywatel", "health", 1100, BridgeResult.Health)

    @Test fun liveWindow() {
        val cases = listOf(1100L to true, 1999L to true, 2000L to false,
            2001L to false, 1099L to false, -1L to false)
        cases.forEach { (now, expected) ->
            assertEquals("time $now", expected, receipt.matchesLive(request, now))
        }
    }

    @Test fun historicalCorrelationRemainsValid() {
        assertTrue(receipt.matches(request, 2001))
    }

    @Test fun wrongSessionRejected() {
        assertFalse(receipt.copy(sessionId = "other").matchesLive(request, 1100))
    }

    @Test fun denialCorrelatesButDoesNotBecomeSuccess() {
        val denied = receipt.copy(result = BridgeResult.Failure(BridgeError.DENIED))
        assertTrue(denied.matchesLive(request, 1100))
        assertTrue(denied.result is BridgeResult.Failure)
    }
}
