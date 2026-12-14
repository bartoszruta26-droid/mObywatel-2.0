// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.math.BigDecimal

class UnhcrPopulationPageTest {
    private val raw = """{"data":[{"time_period":"2025-12","pop_type":"REF_UNHCR","ref_area_adm0":"POL","ref_area_adm0_label":"Poland","unit_measure":"IND","unit_mult":1,"unit_comp":"TOT","obs_value":123}],"pagination":{"page":1,"page_size":20,"has_next":true}}"""
    private fun change(key: String, value: Any): String {
        val root = JSONObject(raw); root.getJSONArray("data").getJSONObject(0).put(key, value); return root.toString()
    }
    @Test fun syntheticPage() { val page = requireNotNull(UnhcrPopulationPageDecoder.decode(raw)); assertEquals(1, page.page); assertTrue(page.hasNext); assertEquals(BigDecimal("123"), page.records.single().observedValue) }
    @Test fun attribution() { assertEquals("UNHCR Refugee Population Statistics Database", UnhcrPopulationPageDecoder.decode(raw)?.attribution) }
    @Test fun missingValueNotZero() { assertNull(requireNotNull(UnhcrPopulationPageDecoder.decode(change("obs_value", JSONObject.NULL))).records.single().observedValue) }
    @Test fun negativeRejected() { assertNull(UnhcrPopulationPageDecoder.decode(change("obs_value", -1))) }
    @Test fun stringValueRejected() { assertNull(UnhcrPopulationPageDecoder.decode(change("obs_value", "123"))) }
    @Test fun wrongMonthRejected() { assertNull(UnhcrPopulationPageDecoder.decode(change("time_period", "2025-99"))) }
    @Test fun zeroMultiplierRejected() { assertNull(UnhcrPopulationPageDecoder.decode(change("unit_mult", 0))) }
    @Test fun invalidPaginationRejected() { val j = JSONObject(raw); j.getJSONObject("pagination").put("page_size", 101); assertNull(UnhcrPopulationPageDecoder.decode(j.toString())) }
    @Test fun noRawExtraFieldsReturned() { assertFalse(requireNotNull(UnhcrPopulationPageDecoder.decode(change("extra", "synthetic-secret"))).toString().contains("synthetic-secret")) }
    @Test fun oversizedRejected() { assertNull(UnhcrPopulationPageDecoder.decode(" ".repeat(500001))) }
}
