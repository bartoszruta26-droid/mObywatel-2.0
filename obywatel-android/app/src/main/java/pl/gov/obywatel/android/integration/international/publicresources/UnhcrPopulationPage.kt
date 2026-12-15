// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.json.JSONObject
import java.math.BigDecimal

internal data class UnhcrPopulationRecord(
    val period: String, val populationType: String, val countryCode: String,
    val countryLabel: String, val unitMeasure: String, val unitMultiplier: BigDecimal,
    val unitComponent: String, val observedValue: BigDecimal?
)
internal data class UnhcrPopulationPage(val records: List<UnhcrPopulationRecord>, val page: Int, val hasNext: Boolean) {
    val attribution: String get() = "UNHCR Refugee Population Statistics Database"
    val source: String get() = "https://refugeedata.unhcr.org/"
}

/** Decodes one user-provided JSON page of the PopStatsOfficial headline view.
 * No HTTP, polling, data collection, extrapolation or summation. */
internal object UnhcrPopulationPageDecoder {
    private val periodPattern = Regex("[0-9]{4}(-(0[1-9]|1[0-2]))?")
    private val codePattern = Regex("[A-Z0-9_]{1,32}")

    fun decode(raw: String): UnhcrPopulationPage? {
        if (raw.length > 500_000) return null
        return runCatching {
            val root = JSONObject(raw)
            val pagination = root.getJSONObject("pagination")
            val page = pagination.opt("page") as? Int ?: error("Missing page")
            val pageSize = pagination.opt("page_size") as? Int ?: error("Missing page size")
            val hasNext = pagination.opt("has_next") as? Boolean ?: error("Missing next flag")
            require(page > 0 && pageSize in 1..100)
            val data = root.getJSONArray("data")
            require(data.length() <= pageSize)
            val records = (0 until data.length()).map { i ->
                val row = data.getJSONObject(i)
                fun string(key: String) = (row.opt(key) as? String ?: error("Missing field")).also {
                    require(it.isNotBlank() && it.length <= 256 && it.none(Char::isISOControl))
                }
                fun number(key: String): BigDecimal {
                    val value = row.opt(key) as? Number ?: error("Missing numeric field")
                    return BigDecimal(value.toString()).also {
                        require(it.signum() >= 0 && it.precision() <= 30 && it.scale() in -12..12)
                    }
                }
                val period = string("time_period").also { require(periodPattern.matches(it)) }
                val type = string("pop_type").also { require(codePattern.matches(it)) }
                val code = string("ref_area_adm0").also { require(codePattern.matches(it)) }
                val measure = string("unit_measure").also { require(codePattern.matches(it)) }
                val component = string("unit_comp").also { require(codePattern.matches(it)) }
                val multiplier = number("unit_mult").also { require(it.signum() > 0) }
                require(row.has("obs_value"))
                val observed = if (row.isNull("obs_value")) null else number("obs_value")
                UnhcrPopulationRecord(period, type, code, string("ref_area_adm0_label"), measure, multiplier, component, observed)
            }
            UnhcrPopulationPage(records, page, hasNext)
        }.getOrNull()
    }
}
