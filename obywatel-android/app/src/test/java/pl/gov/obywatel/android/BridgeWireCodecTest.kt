// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BridgeWireCodecTest {
    private val fixture = JSONObject(requireNotNull(javaClass.getResourceAsStream("/bridge-v1.fixtures.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() })
    private val now = fixture.getLong("observedAtMs")
    private val requestJson = fixture.getJSONObject("request").toString()
    private val request = requireNotNull(BridgeWireCodec.decodeRequest(requestJson.toByteArray(), now))

    @Test fun sharedRequestFixtures() {
        val cases = fixture.getJSONArray("requestCases")
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val actual = BridgeWireCodec.decodeRequest(case.getJSONObject("value").toString().toByteArray(), now)
            assertEquals(case.getString("name"), case.getBoolean("valid"), actual != null)
        }
    }

    @Test fun sharedReceiptFixtures() {
        val cases = fixture.getJSONArray("receiptCases")
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val actual = BridgeWireCodec.decodeReceipt(case.getJSONObject("value").toString().toByteArray(), request, now)
            assertEquals(case.getString("name"), case.getBoolean("valid"), actual != null)
        }
    }

    @Test fun allowsEquivalentAsciiEscapeAndWhitespace() {
        assertEquals(request, BridgeWireCodec.decodeRequest((" \n" + requestJson.replace("request-1", "request-\\u0031") + "\t").toByteArray(), now))
    }

    @Test fun rejectsMalformedWireWithoutCoercion() {
        val bad = listOf(
            requestJson.replace("\"requestId\":", "\"requestId\":\"other\",\"requestId\":"),
            requestJson.replace("\"requestId\":", "\"requestId\":\"other\",\"requestI\\u0064\":"),
            requestJson.replace("{}", "{\"a\":1,\"a\":2}"),
            requestJson.replace("1000000", "1000000.0"),
            requestJson.replace("1000000", "1e6"),
            requestJson.replace("1000000", "true"),
            requestJson.replace("1000000", "\"1000000\""),
            requestJson.replace("1000000", "01000000"),
            requestJson + "{}",
            "\uFEFF" + requestJson,
            requestJson.replace("{}", "[]"),
            requestJson.replace("{}", "{\"a\":{\"b\":{}}}"),
            requestJson.replace("request-1", "request-\\q"),
            requestJson.replace("request-1", "request-\\uZZZZ"),
            requestJson.replace("request-1", "request-\n1"),
            requestJson + " ".repeat(4096),
            requestJson.replace("request-1", "réquest-1")
        )
        for ((i, candidate) in bad.withIndex()) {
            assertNull("invalid wire $i", BridgeWireCodec.decodeRequest(candidate.toByteArray(), now))
        }
        assertNull(BridgeWireCodec.decodeRequest(byteArrayOf(0xff.toByte()), now))
    }
}
