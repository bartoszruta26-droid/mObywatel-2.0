// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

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
    @Test fun restartedModelDoesNotRestoreConsentOrReceipts() {
        val first = BridgeLocalSessionModel()
        assertTrue(confirm(first))
        assertEquals(BridgeResult.Health, call(first)?.result)
        first.close()
        val restarted = BridgeLocalSessionModel()
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(restarted)?.result)
        assertFalse(restarted.revoke(caller))
        assertNull(call(first, time = now + 1))
    }

    @Test fun newSessionNeedsNewRequestAndExplicitConfirmation() {
        val restarted = BridgeLocalSessionModel()
        val next = caller.copy(sessionId = "session-2")
        val body = json.replace("session-1", "session-2").toByteArray()
        assertTrue(restarted.confirmLocally(next, setOf("health"), 999_000, 1_100_000))
        assertNull(restarted.handle(json.toByteArray(), next, now))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(restarted)?.result)
        assertEquals(BridgeResult.Health, restarted.handle(body, next, now)?.result)
    }

    @Test fun concurrentSameRequestReturnsOneCorrelatedLocalReceipt() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        val pool = Executors.newFixedThreadPool(2)
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        try {
            val tasks = (1..2).map {
                pool.submit<BridgeReceipt?> {
                    ready.countDown()
                    check(start.await(5, TimeUnit.SECONDS))
                    call(model)
                }
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            val first = requireNotNull(tasks[0].get(5, TimeUnit.SECONDS))
            assertEquals(BridgeResult.Health, first.result)
            assertEquals(first, tasks[1].get(5, TimeUnit.SECONDS))
        } finally {
            start.countDown()
            pool.shutdownNow()
            check(pool.awaitTermination(5, TimeUnit.SECONDS))
            model.close()
        }
    }

    @Test fun revocationCompletedOnAnotherThreadDeniesCachedReceipt() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertEquals(BridgeResult.Health, call(model)?.result)
        val worker = Executors.newSingleThreadExecutor()
        try {
            assertTrue(worker.submit<Boolean> { model.revoke(caller) }.get(5, TimeUnit.SECONDS))
            assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(model, time = now + 1)?.result)
        } finally {
            worker.shutdownNow()
            check(worker.awaitTermination(5, TimeUnit.SECONDS))
            model.close()
        }
    }
    @Test fun aggregateStatusDistinguishesActiveExpiredAndRevokedSlots() {
        val model = BridgeLocalSessionModel(maxSessions = 3)
        val second = caller.copy(sessionId = "session-2")
        val third = caller.copy(sessionId = "session-3")
        assertEquals(0, model.status(999_000).occupiedSlots)
        assertTrue(model.confirmLocally(caller, setOf("health"), 999_000, 1_001_000))
        assertTrue(model.confirmLocally(second, setOf("health"), 999_000, 1_010_000))
        assertTrue(model.confirmLocally(third, setOf("capabilities"), 999_000, 1_010_000))
        assertTrue(model.revoke(third))
        val before = model.status(1_000_000)
        assertEquals(2, before.activeConfirmations)
        assertEquals(3, before.occupiedSlots)
        val after = model.status(1_001_000)
        assertEquals(1, after.activeConfirmations)
        assertEquals(2, after.inactiveSlots)
        assertEquals("NONE", after.transport)
        assertEquals(0, model.status(1_010_000).activeConfirmations)
        assertEquals(3, model.status(1_010_000).occupiedSlots)
    }

    @Test fun observingRegressedTimeClosesSessionAndClearsStatus() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertEquals(1, model.status(now).activeConfirmations)
        assertEquals(BridgeLocalPhase.CLOSED, model.status(now - 1).phase)
        assertEquals(0, model.status(now + 1).occupiedSlots)
        assertNull(call(model, time = now + 1))
        assertFalse(model.confirmLocally(caller.copy(sessionId = "session-next"), setOf("health"),
            now + 2, 1_100_000))
    }

    @Test fun explicitCloseAndFreshModelHaveDistinctStatus() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        model.close()
        assertEquals(BridgeLocalPhase.CLOSED, model.status(now).phase)
        val fresh = BridgeLocalSessionModel()
        assertEquals(BridgeLocalPhase.OPEN, fresh.status(now).phase)
        assertEquals(0, fresh.status(now).activeConfirmations)
        assertEquals("NONE", fresh.status(now).transport)
    }
    @Test fun expiredConfirmationCannotBeRenewedEvenWithFreshRequest() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertEquals(BridgeResult.Health, call(model)?.result)
        val time = 1_100_000L
        assertEquals(0, model.status(time).activeConfirmations)
        assertFalse(model.confirmLocally(caller, setOf("health"), time, time + 60_000))
        val fresh = json.replace("1000000", "1100000").replace("1060000", "1160000")
            .replace("request-1", "request-2").replace("operation-1", "operation-2")
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(model, fresh, time)?.result)
    }

    @Test fun outOfRangeObservationClosesModelPermanently() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertEquals(BridgeLocalPhase.CLOSED, model.status(Long.MAX_VALUE).phase)
        assertNull(call(model))
        assertFalse(confirm(model))
    }

    @Test fun fullOperationLedgerDoesNotDiscloseNewReceiptOrEvictOldOne() {
        val model = BridgeLocalSessionModel(maxOperations = 1)
        assertTrue(confirm(model))
        val original = requireNotNull(call(model))
        val fresh = json.replace("request-1", "request-2").replace("operation-1", "operation-2")
        assertEquals(BridgeResult.Failure(BridgeError.UNAVAILABLE), call(model, fresh, now + 1)?.result)
        assertEquals(original, call(model, time = now + 2))
        assertTrue(model.revoke(caller))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(model, time = now + 3)?.result)
    }

    @Test fun deniedRequestDoesNotConsumeLocalOperationSlot() {
        val model = BridgeLocalSessionModel(maxOperations = 1)
        assertTrue(confirm(model))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED),
            call(model, json.replace("health", "capabilities"))?.result)
        assertEquals(BridgeResult.Health, call(model)?.result)
        model.close()
    }

    @Test fun identicalOperationKeysAreScopedToConfirmedSessions() {
        val model = BridgeLocalSessionModel(maxOperations = 2)
        val second = caller.copy(sessionId = "session-2")
        assertTrue(confirm(model))
        assertTrue(model.confirmLocally(second, setOf("health"), 999_000, 1_100_000))
        val firstReceipt = requireNotNull(call(model))
        val secondBody = json.replace("session-1", "session-2").toByteArray()
        val secondReceipt = requireNotNull(model.handle(secondBody, second, now))
        assertEquals(BridgeResult.Health, firstReceipt.result)
        assertEquals(BridgeResult.Health, secondReceipt.result)
        assertNotEquals(firstReceipt, secondReceipt)
        assertTrue(model.revoke(caller))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED),
            call(model, time = now + 1)?.result)
        assertEquals(secondReceipt, model.handle(secondBody, second, now + 1))
        model.close()
    }

    @Test fun encodedLocalResponseUsesSameConsentAndReplayBoundary() {
        val model = BridgeLocalSessionModel()
        val input = json.toByteArray()
        val request = requireNotNull(BridgeWireCodec.decodeRequest(input, now))
        val denied = requireNotNull(model.handleEncoded(input, caller, now))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED),
            BridgeWireCodec.decodeLiveReceipt(denied, request, now)?.result)
        val fresh = BridgeLocalSessionModel()
        assertTrue(confirm(fresh))
        val first = requireNotNull(fresh.handleEncoded(input, caller, now))
        assertEquals(BridgeResult.Health,
            BridgeWireCodec.decodeLiveReceipt(first, request, now)?.result)
        assertArrayEquals(first, fresh.handleEncoded(input, caller, now + 1))
        assertTrue(fresh.revoke(caller))
        val revoked = requireNotNull(fresh.handleEncoded(input, caller, now + 2))
        assertEquals(BridgeResult.Failure(BridgeError.DENIED),
            BridgeWireCodec.decodeLiveReceipt(revoked, request, now + 2)?.result)
        fresh.close()
        model.close()
    }

    @Test fun encodedResponseRejectsWrongSessionMalformedInputAndExpiredRequest() {
        val model = BridgeLocalSessionModel()
        assertTrue(confirm(model))
        assertNull(model.handleEncoded(json.toByteArray(), caller.copy(sessionId = "other"), now))
        assertNull(model.handleEncoded("{}".toByteArray(), caller, now))
        val request = requireNotNull(BridgeWireCodec.decodeRequest(json.toByteArray(), now))
        assertNull(model.handleEncoded(json.toByteArray(), caller, request.expiresAtMs))
        assertNull(model.handleEncoded(json.toByteArray(), caller, now))
        assertEquals(BridgeLocalPhase.CLOSED, model.status(request.expiresAtMs).phase)
    }

    @Test fun optionalLocalReservationDoesNotGrantConsentOrRepeatCachedOperation() {
        val reserved = mutableSetOf<String>()
        var calls = 0
        val model = BridgeLocalSessionModel(reserveLocal = { digest ->
            calls++
            if (reserved.add(digest)) BridgeReplayReservation.RESERVED
            else BridgeReplayReservation.ALREADY_SEEN
        })
        assertEquals(BridgeResult.Failure(BridgeError.DENIED), call(model)?.result)
        assertEquals(0, calls)
        // The previous request advanced the observed clock; use fresh local confirmation.
        assertTrue(model.confirmLocally(caller, setOf("health"), now, 1_100_000))
        // Original request predates the grant, so use a new request within it.
        val fresh = JSONObject(json).put("issuedAtMs", now).toString()
        val first = requireNotNull(call(model, fresh))
        assertEquals(BridgeResult.Health, first.result)
        assertEquals(first, call(model, fresh, now + 1))
        assertEquals(1, calls)
        assertEquals(setOf(BridgeReplayKey.from(caller.principalId, caller.sessionId, "operation-1")), reserved)
        model.close()
    }

    @Test fun failedOrPreviouslySeenLocalReservationNeverReturnsSuccess() {
        for (reservation in BridgeReplayReservation.entries.filter { it != BridgeReplayReservation.RESERVED }) {
            val model = BridgeLocalSessionModel(reserveLocal = { reservation })
            assertTrue(confirm(model))
            val expected = if (reservation == BridgeReplayReservation.ALREADY_SEEN)
                BridgeError.DENIED else BridgeError.UNAVAILABLE
            assertEquals(BridgeResult.Failure(expected), call(model)?.result)
            model.close()
        }
        val unavailable = BridgeLocalSessionModel(reserveLocal = { error("fixture") })
        assertTrue(confirm(unavailable))
        assertEquals(BridgeResult.Failure(BridgeError.UNAVAILABLE), call(unavailable)?.result)
        unavailable.close()
    }
}
