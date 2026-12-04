// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BridgeLocalManifestTest {
    private fun resource(name: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream("/$name")).use { it.readBytes() }

    @Test fun canonicalStaticManifest() {
        assertTrue(BridgeWireCodec.matchesLocalManifest(resource("bridge-v1.local-manifest.json")))
    }

    @Test fun sharedManifestCases() {
        val cases = JSONObject(resource("bridge-v1.manifest-fixtures.json").toString(Charsets.UTF_8))
            .getJSONArray("cases")
        for (i in 0 until cases.length()) {
            val item = cases.getJSONObject(i)
            val actual = BridgeWireCodec.matchesLocalManifest(item.getJSONObject("value").toString().toByteArray())
            assertEquals(item.getString("name"), item.getBoolean("valid"), actual)
        }
    }

    @Test fun malformedOrDuplicateManifestRejected() {
        val raw = resource("bridge-v1.local-manifest.json").toString(Charsets.UTF_8)
        assertFalse(BridgeWireCodec.matchesLocalManifest(raw.replace("\"transport\":", "\"transport\":\"NONE\",\"transport\":").toByteArray()))
        assertFalse(BridgeWireCodec.matchesLocalManifest((raw + "{}").toByteArray()))
    }
}
