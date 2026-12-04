// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BridgeConsentRegistryTest {
    private val caller = BridgeCaller("client-1", "session-1")
    private val other = BridgeCaller("client-2", "session-2")
    private val request = BridgeRequest("1.0", "req-1", "session-1", "op-1", "mobywatel",
        "health", 1000, 2000, emptyMap())
    private fun record(store: BridgeConsentRegistry, c: BridgeCaller = caller,
        commands: Set<String> = setOf("health"), end: Long = 2000) =
        store.recordLocalConfirmation(c, commands, 1000, end)

    @Test fun noDefaultGrant() = assertNull(BridgeConsentRegistry().lookup(caller))
    @Test fun explicitGrantPermitsOnlySelectedOperation() {
        val store = BridgeConsentRegistry()
        assertTrue(record(store))
        assertTrue(store.lookup(caller)!!.permits(caller, request, 1100))
        assertFalse(store.lookup(caller)!!.permits(caller, request.copy(command = "capabilities"), 1100))
    }
    @Test fun noForeignCallerGrant() {
        val store = BridgeConsentRegistry()
        assertTrue(record(store))
        assertNull(store.lookup(other))
        assertNull(store.lookup(caller.copy(principalId = "other")))
    }
    @Test fun revocationDisallowsReuse() {
        val store = BridgeConsentRegistry()
        assertTrue(record(store))
        assertTrue(store.revoke(caller))
        assertNull(store.lookup(caller))
        assertFalse(record(store))
        assertFalse(record(store, caller.copy(principalId = "other")))
    }
    @Test fun duplicateSessionCannotBroadenScope() {
        val store = BridgeConsentRegistry()
        assertTrue(record(store))
        assertFalse(record(store, commands = setOf("health", "capabilities")))
        assertFalse(store.lookup(caller)!!.permits(caller, request.copy(command = "capabilities"), 1100))
    }
    @Test fun expiryBoundaryDenied() {
        val store = BridgeConsentRegistry()
        assertTrue(record(store))
        assertFalse(store.lookup(caller)!!.permits(caller, request, 2000))
    }
    @Test fun malformedOrExcessiveGrantRejected() {
        val store = BridgeConsentRegistry()
        assertFalse(record(store, caller.copy(sessionId = "bad id")))
        assertFalse(record(store, caller.copy(principalId = "")))
        assertFalse(record(store, commands = emptySet()))
        assertFalse(record(store, commands = setOf("health", "shell")))
        assertFalse(record(store, end = 1000))
        assertFalse(record(store, end = 901001))
        assertTrue(record(store))
    }
    @Test fun fullRegistryNeverEvictsRevokedSession() {
        val store = BridgeConsentRegistry(1)
        assertTrue(record(store))
        assertTrue(store.revoke(caller))
        assertFalse(record(store, other))
        assertFalse(record(store))
    }
    @Test fun closeDeniesAllFutureGrants() {
        val store = BridgeConsentRegistry()
        assertTrue(record(store))
        store.close()
        assertNull(store.lookup(caller))
        assertFalse(record(store, other))
    }
    @Test fun mutableScopeCannotBroadenGrant() {
        val store = BridgeConsentRegistry()
        val commands = mutableSetOf("health")
        assertTrue(record(store, commands = commands))
        commands.add("capabilities")
        assertFalse(store.lookup(caller)!!.permits(caller, request.copy(command = "capabilities"), 1100))
    }
}
