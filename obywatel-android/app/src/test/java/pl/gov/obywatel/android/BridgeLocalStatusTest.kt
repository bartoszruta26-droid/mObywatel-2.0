// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BridgeLocalStatusTest {
    @Test fun emptyModelIsNotConnected() {
        val status = BridgeLocalStatus.open(0, 0)
        assertEquals(BridgeLocalPhase.OPEN, status.phase)
        assertEquals("LOCAL_MODEL", status.profile)
        assertEquals("NONE", status.transport)
        assertEquals(0, status.activeConfirmations)
        assertEquals(0, status.occupiedSlots)
    }
    @Test fun occupiedSlotsAreNotAllActive() {
        val status = BridgeLocalStatus.open(1, 3)
        assertEquals(1, status.activeConfirmations)
        assertEquals(3, status.occupiedSlots)
        assertEquals(2, status.inactiveSlots)
        assertEquals("NONE", status.transport)
    }
    @Test fun closedStatusHasNoCountsOrTransport() {
        val status = BridgeLocalStatus.closed()
        assertEquals(BridgeLocalPhase.CLOSED, status.phase)
        assertEquals(0, status.activeConfirmations)
        assertEquals(0, status.occupiedSlots)
        assertEquals("NONE", status.transport)
    }
    @Test fun impossibleCountsAreRejected() {
        for ((active, occupied) in listOf(-1 to 0, 1 to 0, 0 to -1, 257 to 257, 0 to 257)) {
            try {
                BridgeLocalStatus.open(active, occupied)
                fail("Impossible counts accepted")
            } catch (_: IllegalArgumentException) { }
        }
        assertEquals(256, BridgeLocalStatus.open(256, 256).activeConfirmations)
    }
}
