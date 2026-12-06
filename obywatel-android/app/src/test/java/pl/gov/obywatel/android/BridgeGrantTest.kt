// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeGrantTest {
    private val now = 1_000_050L
    private val request = BridgeRequest("1.0", "request-1", "session-1", "operation-1", "mobywatel",
        "health", 1_000_000, 1_060_000, emptyMap())
    private val caller = BridgeCaller("client-1", "session-1")

    private fun grant(principal: String = "client-1", session: String = "session-1",
        target: String = "mobywatel", commands: Set<String> = setOf("health"),
        from: Long = 999_000, until: Long = 1_060_000, revoked: Boolean = false) =
        BridgeGrant(principal, session, target, commands, from, until, revoked)

    @Test fun matchingGrantPermits() = assertTrue(grant().permits(caller, request, now))
    @Test fun wrongPrincipalDenied() = assertFalse(grant(principal = "client-2").permits(caller, request, now))
    @Test fun wrongCallerSessionDenied() = assertFalse(grant().permits(caller.copy(sessionId = "session-2"), request, now))
    @Test fun wrongGrantSessionDenied() = assertFalse(grant(session = "session-2").permits(caller, request, now))
    @Test fun wrongTargetDenied() = assertFalse(grant(target = "other").permits(caller, request, now))
    @Test fun wrongCommandDenied() = assertFalse(grant(commands = setOf("capabilities")).permits(caller, request, now))
    @Test fun revokedGrantDenied() = assertFalse(grant(revoked = true).permits(caller, request, now))
    @Test fun expiredGrantDenied() = assertFalse(grant(until = now).permits(caller, request, now))
    @Test fun futureGrantDenied() = assertFalse(grant(from = now + 1).permits(caller, request, now))
    @Test fun requestPredatingGrantDenied() = assertFalse(grant(from = request.issuedAtMs + 1).permits(caller, request, now))
    @Test fun requestOutlivingGrantDenied() = assertFalse(grant(until = request.expiresAtMs - 1).permits(caller, request, now))
    @Test fun malformedRequestDenied() = assertFalse(grant().permits(caller, request.copy(command = "shell"), now))
    @Test fun emptyCallerIdentityDenied() = assertFalse(grant(principal = "").permits(BridgeCaller("", "session-1"), request, now))
    @Test fun malformedGrantDenied() = assertFalse(grant(commands = setOf("health", "shell")).permits(caller, request, now))

    @Test fun mutableCommandSourceCannotExpandGrant() {
        val commands = mutableSetOf("capabilities")
        val immutable = grant(commands = commands)
        commands.add("health")
        assertFalse(immutable.permits(caller, request, now))
    }
    @Test fun invalidSessionIsNotActive() {
        assertFalse(grant(session = "bad id").isActiveAt(now))
        assertFalse(grant(session = "").isActiveAt(now))
        assertFalse(grant(session = "a".repeat(65)).isActiveAt(now))
    }

    @Test fun durationAndTimestampBoundApplyToDirectGrantAndStatus() {
        for (until in listOf(1_899_001L, 9_007_199_254_740_992L, Long.MAX_VALUE)) {
            val invalid = grant(until = until)
            assertFalse(invalid.isActiveAt(now))
            assertFalse(invalid.permits(caller, request, now))
        }
        val bounded = grant(until = 1_899_000L)
        assertTrue(bounded.isActiveAt(now))
        assertTrue(bounded.permits(caller, request, now))
    }

    @Test fun activeStatusAndPermissionAgreeOnTemporalAndScopeDenials() {
        for (invalid in listOf(grant(until = now), grant(from = now + 1),
            grant(revoked = true), grant(commands = emptySet()), grant(target = "other"),
            grant(principal = ""))) {
            assertFalse(invalid.isActiveAt(now))
            assertFalse(invalid.permits(caller, request, now))
        }
        assertTrue(grant().isActiveAt(now))
        assertTrue(grant().permits(caller, request, now))
    }
}
