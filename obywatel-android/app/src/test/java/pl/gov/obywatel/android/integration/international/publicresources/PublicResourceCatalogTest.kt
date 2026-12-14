// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test

class PublicResourceCatalogTest {
    @Test fun uniqueIds() { val all = PublicResourceCatalog.list(); assertEquals(6, all.size); assertEquals(all.size, all.map { it.id }.distinct().size) }
    @Test fun lawFilter() { assertEquals(setOf("un-library", "ods"), PublicResourceCatalog.list(PublicResourceCategory.LAW).map { it.id }.toSet()) }
    @Test fun migrationFilter() { assertEquals(2, PublicResourceCatalog.list(PublicResourceCategory.MIGRATION).size) }
    @Test fun terminologyFilter() { assertEquals("unterm", PublicResourceCatalog.list(PublicResourceCategory.TERMINOLOGY).single().id) }
    @Test fun humanRightsFilter() { assertEquals("ohchr-uhri", PublicResourceCatalog.list(PublicResourceCategory.HUMAN_RIGHTS).single().id) }
    @Test fun polishQuery() { assertEquals("unhcr-help", PublicResourceCatalog.list(query = "UCHODŹCY").single().id) }
    @Test fun multiTermQuery() { assertEquals("unhcr-data", PublicResourceCatalog.list(query = "UNHCR statystyki").single().id) }
    @Test fun unknownQuery() { assertTrue(PublicResourceCatalog.list(query = "nieistniejące").isEmpty()) }
    @Test fun officialHttpsOnly() { PublicResourceCatalog.list().forEach { assertEquals("https", PublicResourceCatalog.officialUri(it.id)?.scheme); assertNotNull(PublicResourceCatalog.officialUri(it.id)?.host) } }
    @Test fun arbitraryUrlIsNotId() { assertNull(PublicResourceCatalog.officialUri("https://example.com/")); assertNull(PublicResourceCatalog.lookup("unknown")) }
}
