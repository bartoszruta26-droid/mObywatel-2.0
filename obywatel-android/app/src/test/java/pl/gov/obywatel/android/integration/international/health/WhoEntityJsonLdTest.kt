// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WhoEntityJsonLdTest {
    private val raw = """{"@id":"http://id.who.int/icd/release/11/2026-01/mms/123","code":"TEST","title":{"@language":"en","@value":"Synthetic label"}}"""
    private fun change(key: String, value: Any) = JSONObject(raw).put(key, value).toString()
    @Test fun parsesMms() { val r = requireNotNull(WhoEntityJsonLd.decode(raw)); assertEquals(HealthReferenceSystem.ICD11, r.reference.system); assertEquals("2026-01", r.reference.release); assertEquals("Synthetic label", r.reference.originalLabel) }
    @Test fun parsesIcf() { assertEquals(HealthReferenceSystem.ICF, WhoEntityJsonLd.decode(raw.replace("/mms/", "/icf/"))?.reference?.system) }
    @Test fun originalUriPreserved() { assertEquals("http://id.who.int/icd/release/11/2026-01/mms/123", WhoEntityJsonLd.decode(raw)?.entityId) }
    @Test fun wrongHostRejected() { assertNull(WhoEntityJsonLd.decode(raw.replace("id.who.int", "example.invalid"))) }
    @Test fun rejectFoundationUri() { assertNull(WhoEntityJsonLd.decode(change("@id", "http://id.who.int/icd/entity/123"))) }
    @Test fun rejectCodeCombination() { assertNull(WhoEntityJsonLd.decode(change("code", "A/B"))) }
    @Test fun rejectWrongRelease() { assertNull(WhoEntityJsonLd.decode(raw.replace("2026-01", "2026-99"))) }
    @Test fun requiresLanguage() { assertNull(WhoEntityJsonLd.decode(change("title", JSONObject().put("@value", "Test")))) }
    @Test fun noExternalContextResolution() { assertNotNull(WhoEntityJsonLd.decode(change("@context", "https://example.invalid/context"))) }
    @Test fun sizeLimit() { assertNull(WhoEntityJsonLd.decode(" ".repeat(250001))) }
}
