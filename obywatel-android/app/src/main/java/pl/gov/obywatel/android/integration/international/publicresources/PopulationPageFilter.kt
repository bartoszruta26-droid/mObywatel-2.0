// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import java.util.Locale

/** Filters only records in the imported page. Does not aggregate, extrapolate or fetch another page. */
internal data class PopulationPageFilter(
    val country: String? = null,
    val period: String? = null,
    val populationType: String? = null,
    val includeMissing: Boolean = true
)
internal object PopulationPageView {
    fun filter(page: UnhcrPopulationPage, filter: PopulationPageFilter): List<UnhcrPopulationRecord> {
        val country = filter.country?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val period = filter.period?.trim()?.takeIf { it.isNotEmpty() }
        val type = filter.populationType?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        return page.records.filter { row ->
            (country == null || row.countryCode.uppercase(Locale.ROOT) == country) &&
                (period == null || row.period == period) &&
                (type == null || row.populationType.uppercase(Locale.ROOT) == type) &&
                (filter.includeMissing || row.observedValue != null)
        }
    }

    fun countries(page: UnhcrPopulationPage): List<String> = page.records.map { it.countryCode }.distinct().sorted()
    fun periods(page: UnhcrPopulationPage): List<String> = page.records.map { it.period }.distinct().sortedDescending()
    fun types(page: UnhcrPopulationPage): List<String> = page.records.map { it.populationType }.distinct().sorted()
}
