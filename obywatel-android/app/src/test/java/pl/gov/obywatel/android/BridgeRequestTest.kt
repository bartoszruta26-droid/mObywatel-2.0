// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeRequestTest {
    private val now = 1_000_000L
    private val base = BridgeRequest("1.0", "request-1", "session-1", "operation-1", "mobywatel",
        "health", now, now + 60_000, emptyMap())

    @Test fun healthAccepted() = assertTrue(base.isValidAt(now))
    @Test fun capabilitiesAccepted() = assertTrue(base.copy(command = "capabilities").isValidAt(now))
    @Test fun wrongVersionRejected() = assertFalse(base.copy(protocolVersion = "2.0").isValidAt(now))
    @Test fun wrongTargetRejected() = assertFalse(base.copy(target = "other").isValidAt(now))
    @Test fun unknownCommandRejected() = assertFalse(base.copy(command = "shell").isValidAt(now))
    @Test fun unexpectedArgumentRejected() = assertFalse(base.copy(arguments = mapOf("url" to "https://example.com")).isValidAt(now))
    @Test fun emptyRequestIdRejected() = assertFalse(base.copy(requestId = "").isValidAt(now))
    @Test fun malformedSessionRejected() = assertFalse(base.copy(sessionId = "bad id").isValidAt(now))
    @Test fun oversizedOperationKeyRejected() = assertFalse(base.copy(operationKey = "x".repeat(65)).isValidAt(now))
    @Test fun expirationAtNowRejected() = assertFalse(base.copy(issuedAtMs = now - 1000, expiresAtMs = now).isValidAt(now))
    @Test fun futureIssuedAtRejected() = assertFalse(base.copy(issuedAtMs = now + 1, expiresAtMs = now + 1000).isValidAt(now))
    @Test fun excessiveTtlRejected() = assertFalse(base.copy(expiresAtMs = now + 60_001).isValidAt(now))
    @Test fun negativeTimestampRejected() = assertFalse(base.copy(issuedAtMs = -1).isValidAt(now))
    @Test fun invertedIntervalRejected() = assertFalse(base.copy(expiresAtMs = now - 1).isValidAt(now))
    @Test fun extremeExpirationRejected() = assertFalse(base.copy(expiresAtMs = Long.MAX_VALUE).isValidAt(now))
    @Test fun largestInteroperableTimestampAccepted() {
        val max = 9_007_199_254_740_991L
        assertTrue(base.copy(issuedAtMs = max - 1, expiresAtMs = max).isValidAt(max - 1))
    }

    @Test fun timestampOutsideInteroperableRangeRejected() {
        val max = 9_007_199_254_740_991L
        assertFalse(base.copy(issuedAtMs = max - 1, expiresAtMs = max + 1).isValidAt(max - 1))
    }

    @Test fun issuedTimestampOutsideInteroperableRangeRejected() {
        val max = 9_007_199_254_740_991L
        assertFalse(base.copy(issuedAtMs = max + 1, expiresAtMs = max + 2).isValidAt(max + 1))
    }
}
