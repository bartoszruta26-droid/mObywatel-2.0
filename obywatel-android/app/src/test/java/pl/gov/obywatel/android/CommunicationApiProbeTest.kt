// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import okhttp3.FormBody
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CommunicationApiProbeTest {
    @Test fun onlyDocumentedEndpointsAreEligible() {
        assertTrue(supportsCommunicationApiProbe(CommunicationApiService.MOODLE,
            "https://example.invalid/moodle/webservice/rest/server.php"))
        assertTrue(supportsCommunicationApiProbe(CommunicationApiService.JOOMLA,
            "https://example.invalid/joomla/api/index.php/v1/content/articles"))
        for (endpoint in listOf("https://example.invalid/other", "http://example.invalid/webservice/rest/server.php",
            "https://user@example.invalid/webservice/rest/server.php",
            "https://example.invalid/webservice/rest/server.php?key=fixture")) {
            assertFalse(supportsCommunicationApiProbe(CommunicationApiService.MOODLE, endpoint))
        }
        assertFalse(supportsCommunicationApiProbe(CommunicationApiService.AI,
            "https://example.invalid/v1/models"))
    }

    @Test fun moodleFixtureUsesBodyNotUrlOrHeaders() {
        val token = "synthetic-fixture-Aa09"
        val profile = CommunicationApiProfile(CommunicationApiService.MOODLE,
            "https://example.invalid/webservice/rest/server.php", token)
        val request = buildCommunicationApiProbeRequest(profile)
        assertEquals("POST", request.method)
        assertFalse(request.url.toString().contains(token))
        assertNull(request.header("Authorization"))
        assertNull(request.header("X-Joomla-Token"))
        val body = request.body as FormBody
        val params = (0 until body.size).associate { body.name(it) to body.value(it) }
        assertEquals(mapOf("wstoken" to token, "wsfunction" to "core_webservice_get_site_info",
            "moodlewsrestformat" to "json"), params)
    }

    @Test fun joomlaFixtureUsesHeaderAndSingleReadOnlyOperation() {
        val token = "synthetic-fixture-Bb09"
        val profile = CommunicationApiProfile(CommunicationApiService.JOOMLA,
            "https://example.invalid/api/index.php/v1/content/articles", token)
        val request = buildCommunicationApiProbeRequest(profile)
        assertEquals("GET", request.method)
        assertEquals(token, request.header("X-Joomla-Token"))
        assertEquals("1", request.url.queryParameter("list[limit]"))
        assertFalse(request.url.toString().contains(token))
        assertNull(request.body)
        assertNull(request.header("Authorization"))
    }

    @Test fun invalidHttpAndApplicationResultsAreDistinguished() {
        val expected = mapOf(302 to CommunicationApiProbeResult.REDIRECT_BLOCKED,
            401 to CommunicationApiProbeResult.CREDENTIAL_REJECTED,
            403 to CommunicationApiProbeResult.PERMISSION_DENIED,
            404 to CommunicationApiProbeResult.ENDPOINT_UNAVAILABLE,
            429 to CommunicationApiProbeResult.RATE_LIMITED,
            503 to CommunicationApiProbeResult.SERVER_ERROR)
        for ((status, result) in expected) assertEquals(result, classifyCommunicationApiHttp(status))
        assertNull(classifyCommunicationApiHttp(200))
        assertEquals(CommunicationApiProbeResult.CREDENTIAL_REJECTED,
            classifyMoodleApiPayload(JSONObject("""{"exception":"fixture","errorcode":"invalidtoken","message":"never log this"}""")))
        assertEquals(CommunicationApiProbeResult.PERMISSION_DENIED,
            classifyMoodleApiPayload(JSONObject("""{"exception":"fixture","errorcode":"accessexception"}""")))
        assertEquals(CommunicationApiProbeResult.SERVICE_RESPONSE,
            classifyMoodleApiPayload(JSONObject("""{"userid":1,"functions":[]}""")))
        assertEquals(CommunicationApiProbeResult.UNEXPECTED_RESPONSE, classifyMoodleApiPayload(JSONObject("{}")))
        assertEquals(CommunicationApiProbeResult.SERVICE_RESPONSE, classifyJoomlaApiPayload(JSONObject("""{"data":[]}""")))
        assertEquals(CommunicationApiProbeResult.UNEXPECTED_RESPONSE, classifyJoomlaApiPayload(JSONObject("""{"errors":[]}""")))
    }

    @Test fun noProbeUsesUnsavedAddressOrSecret() {
        val service = CommunicationApiService.MOODLE
        val saved = "https://example.invalid/webservice/rest/server.php"
        assertTrue(canCheckSavedCommunicationApi(service, saved, saved, false))
        assertFalse(canCheckSavedCommunicationApi(service, saved, saved, true))
        assertFalse(canCheckSavedCommunicationApi(service, null, saved, false))
        assertFalse(canCheckSavedCommunicationApi(service, saved,
            "https://other.invalid/webservice/rest/server.php", false))
        assertFalse(canCheckSavedCommunicationApi(service, saved,
            "https://example.invalid:8443/webservice/rest/server.php", false))
        assertFalse(canCheckSavedCommunicationApi(CommunicationApiService.AI,
            "https://example.invalid/v1/models", "https://example.invalid/v1/models", false))
    }

    @Test fun errorTextIsNotCopiedIntoClassifications() {
        val payload = JSONObject("""{"exception":"fixture","errorcode":"unknown","message":"synthetic-private-fixture"}""")
        val result = classifyMoodleApiPayload(payload)
        assertEquals(CommunicationApiProbeResult.UNEXPECTED_RESPONSE, result)
        assertFalse(result.userMessage().contains("synthetic-private-fixture"))
        assertFalse(result.toString().contains("synthetic-private-fixture"))
    }

    @Test fun gateDoesNotPermitASecondExchange() {
        val gate = CommunicationSingleExchangeGate()
        gate.acquire()
        assertThrows(java.io.IOException::class.java) { gate.acquire() }
        assertThrows(java.io.IOException::class.java) { gate.acquire() }
        CommunicationSingleExchangeGate().acquire()
    }

    @Test fun malformedSuccessPayloadsAreRejected() {
        for (payload in listOf(
            """{"userid":1,"functions":null}""",
            """{"userid":1,"functions":{}}""",
            """{"userid":0,"functions":[]}"""
        )) assertEquals(CommunicationApiProbeResult.UNEXPECTED_RESPONSE,
            classifyMoodleApiPayload(JSONObject(payload)))
        assertEquals(CommunicationApiProbeResult.UNEXPECTED_RESPONSE,
            classifyJoomlaApiPayload(JSONObject("""{"data":[],"exception":"fixture"}""")))
    }

    @Test fun aiGatewayIsNotEligibleForUnverifiedNetworkAdapter() {
        val endpoint = "https://example.invalid/v1/models"
        val service = CommunicationApiService.AI_GATEWAY
        assertFalse(supportsCommunicationApiProbe(service, endpoint))
        assertFalse(canCheckSavedCommunicationApi(service, endpoint, endpoint, false))
        val profile = CommunicationApiProfile(service, endpoint, "synthetic-gateway-token")
        assertThrows(IllegalArgumentException::class.java) {
            buildCommunicationApiProbeRequest(profile)
        }
    }
}
