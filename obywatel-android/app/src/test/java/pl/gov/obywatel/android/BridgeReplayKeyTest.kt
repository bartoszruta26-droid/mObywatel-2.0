// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BridgeReplayKeyTest {
    private val key = BridgeReplayKey.from("client-1", "session-1", "operation-1")!!
    @Test fun stableLowercaseDigest() {
        assertEquals(64, key.length)
        assertTrue(key.all { it in "0123456789abcdef" })
        assertEquals(key, BridgeReplayKey.from("client-1", "session-1", "operation-1"))
    }
    @Test fun scopesAreDistinct() {
        assertNotEquals(key, BridgeReplayKey.from("client-2", "session-1", "operation-1"))
        assertNotEquals(key, BridgeReplayKey.from("client-1", "session-2", "operation-1"))
        assertNotEquals(key, BridgeReplayKey.from("client-1", "session-1", "operation-2"))
    }
    @Test fun invalidIdsRejected() {
        assertNull(BridgeReplayKey.from("", "session-1", "operation-1"))
        assertNull(BridgeReplayKey.from("client-1", "s:1", "operation-1"))
        assertNull(BridgeReplayKey.from("client-1", "session-1", "x".repeat(65)))
        assertNull(BridgeReplayKey.from("client-1", "session-1", "ż"))
    }
    @Test fun maximumLengthAllowed() {
        assertNotNull(BridgeReplayKey.from("a".repeat(64), "s", "o"))
    }
}
