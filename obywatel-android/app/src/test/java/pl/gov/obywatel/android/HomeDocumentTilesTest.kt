// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class HomeDocumentTilesTest {
    private val options = listOf("vat_a", "vat_b", "passport", "identity").map { Triple(it, it, 1) }
    private fun ids(p: Map<String, String>, section: String) = homeDocumentTiles(options, p, section).map { it.first }

    @Test fun vatCanBeRemovedAfterImport() {
        val p = mapOf("vat_a" to "other", "passport" to "dashboard", "identity" to "dashboard")
        assertEquals(listOf("passport"), ids(p, "dashboard"))
        assertEquals(listOf("vat_group"), ids(p, "other"))
        val mixed = p + ("vat_b" to "dashboard")
        assertEquals(listOf("passport", "vat_group"), ids(mixed, "dashboard"))
        assertTrue(ids(mixed, "other").isEmpty())
        val hidden = hideVatDocuments(mixed)
        assertEquals(listOf("passport"), ids(hidden, "dashboard"))
        assertTrue(ids(hidden, "other").isEmpty())
        assertEquals("dashboard", hidden["identity"])
    }

    @Test fun visibleCombinesBothSections() {
        val values = listOf("dashboard", "other", "hidden", null)
        assertEquals(values.take(2), values.filter { matchesPlacement(it, "visible") })
        assertEquals(values.takeLast(2), values.filter { matchesPlacement(it, "hidden") })
        for (section in values.take(2)) assertEquals(listOf(section), values.filter { matchesPlacement(it, section!!) })
    }
}
