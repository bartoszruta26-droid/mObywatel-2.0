// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class GenieResponsePreviewTest {
    private val request = SandboxRequest(ExternalService.GENIE, enabled = true, explicitConsent = true, reviewedContract = true)
    private val raw = """{"fixtureVersion":1,"synthetic":true,"text":"Test answer","sources":[{"label":"Test source","reference":"fixture:1"}]}"""
    @Test fun validFixture() { val result = requireNotNull(GenieResponsePreview.decode(raw, request)); assertEquals("Test answer", result.text); assertEquals("fixture:1", result.sources.single().reference); assertFalse(result.verified) }
    @Test fun disabled() { assertNull(GenieResponsePreview.decode(raw, request.copy(enabled = false))) }
    @Test fun privateDataBlocked() { assertNull(GenieResponsePreview.decode(raw, request.copy(dataKind = ExternalDataKind.HEALTH))) }
    @Test fun wrongService() { assertNull(GenieResponsePreview.decode(raw, request.copy(service = ExternalService.GOVSTACK))) }
    @Test fun unreviewedContract() { assertNull(GenieResponsePreview.decode(raw, request.copy(reviewedContract = false))) }
    @Test fun ignoresUnknownAction() { val altered = JSONObject(raw).put("toolCall", "synthetic-action").toString(); assertFalse(requireNotNull(GenieResponsePreview.decode(altered, request)).toString().contains("synthetic-action")) }
    @Test fun wrongVersion() { assertNull(GenieResponsePreview.decode(JSONObject(raw).put("fixtureVersion", 2).toString(), request)) }
    @Test fun hugeTextRejected() { assertNull(GenieResponsePreview.decode(JSONObject(raw).put("text", "x".repeat(8001)).toString(), request)) }
    @Test fun noSourceAllowed() { val altered = JSONObject(raw).put("sources", org.json.JSONArray()).toString(); assertTrue(requireNotNull(GenieResponsePreview.decode(altered, request)).sources.isEmpty()) }
    @Test fun malformed() { assertNull(GenieResponsePreview.decode("{", request)) }
}
