// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal fun matchesPlacement(value: String?, filter: String): Boolean = when (filter) {
    "all" -> true
    "visible" -> value == "dashboard" || value == "other"
    "hidden" -> value == null || value == "hidden"
    else -> value == filter
}

internal fun hideVatDocuments(placements: Map<String, String>) =
    placements.mapValues { (id, value) -> if (id.startsWith("vat_")) "hidden" else value }

internal fun homeDocumentTiles(
    options: List<Triple<String, String, Int>>, placements: Map<String, String>, section: String
): List<Triple<String, String, Int>> {
    val items = options.distinctBy { it.first }
    val normal = items.filter { (id, _, _) ->
        id != "identity" && !id.startsWith("vat_") && placements[id] == section
    }
    // A mixed VAT group has one entry point, prioritising the main section.
    val vat = items.filter { it.first.startsWith("vat_") }
    val first = vat.firstOrNull { placements[it.first] == "dashboard" }
        ?: vat.firstOrNull { placements[it.first] == "other" } ?: return normal
    return if (placements[first.first] == section) normal + Triple("vat_group", "Służba VAT", first.third)
        else normal
}
