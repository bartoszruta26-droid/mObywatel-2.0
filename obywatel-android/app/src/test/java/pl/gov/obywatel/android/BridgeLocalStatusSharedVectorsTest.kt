// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BridgeLocalStatusSharedVectorsTest {
    @Test fun acceptedFixturesMatchNativeAggregateStatus() {
        val raw = requireNotNull(javaClass.getResourceAsStream("/local-status-v1.fixtures.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val cases = JSONObject(raw).getJSONArray("cases")
        var accepted = 0
        for (i in 0 until cases.length()) {
            val item = cases.getJSONObject(i)
            val expected = item.getString("expected")
            if (expected == "UNVERIFIED") continue // Android does not decode a wire status message.
            val value = item.getJSONObject("value")
            val status = when (expected) {
                "LOCAL_OPEN" -> BridgeLocalStatus.open(value.getInt("activeConfirmations"), value.getInt("occupiedSlots"))
                "LOCAL_CLOSED" -> BridgeLocalStatus.closed()
                else -> error("Unknown fixture")
            }
            assertEquals(value.getString("phase"), status.phase.name)
            assertEquals(value.getString("profile"), status.profile)
            assertEquals(value.getString("transport"), status.transport)
            assertEquals(value.getInt("activeConfirmations"), status.activeConfirmations)
            assertEquals(value.getInt("occupiedSlots"), status.occupiedSlots)
            assertEquals(value.getInt("inactiveSlots"), status.inactiveSlots)
            accepted++
        }
        assertEquals(6, accepted)
    }
}
