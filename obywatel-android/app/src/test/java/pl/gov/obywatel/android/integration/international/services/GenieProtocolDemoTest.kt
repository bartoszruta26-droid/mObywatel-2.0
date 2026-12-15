// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GenieProtocolDemoTest {
    @Test fun documentedRequestShape() { val j = JSONObject(GenieProtocolDemo.requestBody()); assertEquals("Synthetic example question", j.getString("question")); assertEquals("en", j.getJSONObject("context").getString("language")); assertFalse(j.has("token")) }
    @Test fun consentRequired() { assertNull(GenieProtocolDemo.run(false)) }
    @Test fun syntheticResponse() { val r = requireNotNull(GenieProtocolDemo.run(true)); assertEquals(GenieStreamStatus.COMPLETE, r.status); assertEquals("Synthetic response.", r.text); assertEquals(0, r.sourceCount) }
}
