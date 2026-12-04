// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BridgeReplaySharedVectorsTest {
    @Test fun exactSharedVectors() {
        val raw = requireNotNull(javaClass.getResourceAsStream("/replay-v1.fixtures.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val cases = JSONObject(raw).getJSONArray("cases")
        for (i in 0 until cases.length()) {
            val item = cases.getJSONObject(i)
            val expected = if (item.isNull("digest")) null else item.getString("digest")
            assertEquals("vector $i", expected, BridgeReplayKey.from(
                item.getString("principalId"), item.getString("sessionId"), item.getString("operationKey")))
        }
    }
}
