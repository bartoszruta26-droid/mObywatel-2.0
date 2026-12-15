// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class PopulationPageFilterTest {
    private fun row(country: String, period: String, type: String, value: BigDecimal?) =
        UnhcrPopulationRecord(period, type, country, country, "IND", BigDecimal.ONE, "TOT", value)
    private val page = UnhcrPopulationPage(listOf(
        row("POL", "2025-12", "REF", BigDecimal.TEN),
        row("DEU", "2025-12", "REF", BigDecimal.ZERO),
        row("POL", "2024-12", "ASY", null)
    ), 2, true)
    @Test fun noFilter() { assertEquals(page.records, PopulationPageView.filter(page, PopulationPageFilter())) }
    @Test fun countryFilter() { assertEquals(2, PopulationPageView.filter(page, PopulationPageFilter(country = " pol ")).size) }
    @Test fun periodFilter() { assertEquals(2, PopulationPageView.filter(page, PopulationPageFilter(period = "2025-12")).size) }
    @Test fun typeFilter() { assertEquals("ASY", PopulationPageView.filter(page, PopulationPageFilter(populationType = "asy")).single().populationType) }
    @Test fun combinedFilter() { assertEquals("POL", PopulationPageView.filter(page, PopulationPageFilter("POL", "2025-12", "REF")).single().countryCode) }
    @Test fun missingNotZero() { val r = PopulationPageView.filter(page, PopulationPageFilter(includeMissing = false)); assertEquals(2, r.size); assertTrue(r.any { it.observedValue == BigDecimal.ZERO }) }
    @Test fun emptyMatch() { assertTrue(PopulationPageView.filter(page, PopulationPageFilter(country = "ZZZ")).isEmpty()) }
    @Test fun uniqueSortedCountries() { assertEquals(listOf("DEU", "POL"), PopulationPageView.countries(page)) }
    @Test fun sortedPeriods() { assertEquals(listOf("2025-12", "2024-12"), PopulationPageView.periods(page)) }
    @Test fun types() { assertEquals(listOf("ASY", "REF"), PopulationPageView.types(page)) }
}
