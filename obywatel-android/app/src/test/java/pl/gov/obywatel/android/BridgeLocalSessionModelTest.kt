// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BridgeLocalSessionModelTest {
    private val fixture = JSONObject(requireNotNull(javaClass.getResourceAsStream("/bridge-v1.fixtures.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() })
    private val now = fixture.getLong("observedAtMs")
    private val json = fixture.getJSONObject("request").toString()
    private val caller = BridgeCaller("client-1", "session-1")
    private fun call(model: BridgeLocalSessionModel, body: String = json, time: Long = now) =
        model.handle(body.toByteArray(), caller, time)
    private fun confirm(model: BridgeLocalSessionModel, commands: Set<String> = setOf("health")) =
        model.confirmLocally(caller, commands, 999_000, 1_100_000)

    @Test fun noConfirmationMeansDenied() {
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(BridgeLocalSessionModel())?.result)
    }
    @Test fun confirmationAndReplayReturnSameLocalReceipt() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        val first = requireNotNull(call(model))
        assertEquals(BridgeResult.Health, first.result)
        assertEquals(first, call(model, time = now + 1))
    }
    @Test fun revocationDeniesPreviouslyCachedReceiptAndNewRequest() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertEquals(BridgeResult.Health, call(model)?.result)
        assertTrue(model.revoke(caller))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(model)?.result)
        val new = json.replace("operation-1", "operation-2").replace("request-1", "request-2")
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(model, new)?.result)
        assertFalse(confirm(model))
    }
    @Test fun wrongPrincipalCannotRevokeOrReadGrant() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        val wrong = caller.copy(principalId = "other")
        assertFalse(model.revoke(wrong))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), model.handle(json.toByteArray(), wrong, now)?.result)
        assertEquals(BridgeResult.Health, call(model)?.result)
    }
    @Test fun scopeCannotBeBroadenedWithinSession() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertFalse(confirm(model, setOf("health", "capabilities")))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED),
            call(model, json.replace("health", "capabilities"))?.result)
    }
    @Test fun closeDropsEndpointAndRejectsFutureConfirmation() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertNotNull(call(model))
        model.close()
        assertNull(call(model))
        assertFalse(confirm(model))
        assertFalse(model.revoke(caller))
    }
    @Test fun clockRegressionClosesModelAndDoesNotReactivateGrant() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertEquals(BridgeResult.Health, call(model)?.result)
        val new = json.replace("operation-1", "operation-2").replace("request-1", "request-2")
        assertNull(call(model, new, now - 1))
        assertNull(call(model, time = now + 1))
        assertFalse(model.confirmLocally(caller.copy(sessionId = "session-2"), setOf("health"), now + 2, 1_100_000))
    }
    @Test fun invalidObservedClockClosesModel() {
        val model = BridgeLocalSessionModel()
        assertNull(call(model, time = -1))
        assertFalse(confirm(model))
    }
    @Test fun equalObservedTimesRemainAllowed() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        val first = requireNotNull(call(model))
        assertEquals(first, call(model))
    }
}
