// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BridgeLocalEndpointTest {
    private val fixture = JSONObject(requireNotNull(javaClass.getResourceAsStream("/bridge-v1.fixtures.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() })
    private val now = fixture.getLong("observedAtMs")
    private val json = fixture.getJSONObject("request").toString()
    private val caller = BridgeCaller("client-1", "session-1")
    private var authorized = true
    private var failLookup = false
    private val endpoint = BridgeLocalEndpoint(2) { c ->
        if (failLookup) throw IllegalStateException("test")
        if (authorized) BridgeGrant(c.principalId, c.sessionId, "mobywatel",
            setOf("health", "capabilities"), 999_000, 1_100_000, false) else null
    }

    private fun call(body: String = json, c: BridgeCaller = caller, time: Long = now) =
        endpoint.handle(body.toByteArray(), c, time)

    @Test fun firstRequestReturnsLocalResult() = assertEquals(BridgeResult.Health, call()?.result)

    @Test fun sameRequestReturnsSameReceipt() {
        val first = requireNotNull(call())
        assertEquals(first, call(time = now + 1))
    }

    @Test fun changedRequestIdCannotReuseKey() {
        call()
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(json.replace("request-1", "request-2"))?.result)
    }

    @Test fun changedCommandCannotReuseKey() {
        call()
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(json.replace("health", "capabilities"))?.result)
    }

    @Test fun unauthenticatedSessionDoesNotGetReceipt() = assertNull(call(c = caller.copy(sessionId = "session-2")))

    @Test fun revokedGrantCannotReadCachedReceipt() {
        call()
        authorized = false
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call()?.result)
    }

    @Test fun failedAuthorityLookupDenies() {
        failLookup = true
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call()?.result)
    }

    @Test fun fullLedgerDoesNotEvictEarlierKeys() {
        val first = requireNotNull(call())
        assertEquals(BridgeResult.Capabilities,
            call(json.replace("operation-1", "operation-2").replace("request-1", "request-2").replace("health", "capabilities"))?.result)
        assertEquals(BridgeResult.Failure(BridgeError.UNAVAILABLE),
            call(json.replace("operation-1", "operation-3").replace("request-1", "request-3"))?.result)
        assertEquals(first, call())
    }

    @Test fun invalidWireDoesNotReturnReceipt() = assertNull(call("{}"))
    @Test fun expiredRequestDoesNotReturnReceipt() = assertNull(call(time = 1_060_000))

    @Test fun expiredKeyCannotBeReusedWithinEndpointLifetime() {
        call()
        val changed = JSONObject(json).put("issuedAtMs", 1_060_000).put("expiresAtMs", 1_100_000).toString()
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(changed, time = 1_060_100)?.result)
    }

    @Test fun clockRegressionDoesNotReturnFutureReceipt() {
        call()
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(time = now - 1)?.result)
    }
}
