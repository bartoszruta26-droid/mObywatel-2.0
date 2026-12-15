// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test

class UnFormsCatalogTest {
    @Test fun tenDistinctEntries() {
        val entries = UnFormsCatalog.list()
        assertEquals(10, entries.size)
        assertEquals(10, entries.map { it.id }.toSet().size)
    }
    @Test fun allLinksHttpsAndKnownHosts() {
        val hosts = setOf("complaints.ohchr.org","spsubmission.ohchr.org","www.un.org","indico.un.org","help.unhcr.org")
        UnFormsCatalog.list().forEach {
            val uri = requireNotNull(UnFormsCatalog.officialUri(it.id))
            assertEquals("https", uri.scheme)
            assertTrue(uri.host in hosts)
            assertNull(uri.userInfo)
            assertNull(uri.query)
        }
    }
    @Test fun unknownIdDoesNotResolve() { assertNull(UnFormsCatalog.officialUri("https://example.org")) }
    @Test fun polishSearchWithoutAccents() { assertEquals(listOf("ohchr-hrc"),UnFormsCatalog.list("rady czlowieka").map { it.id }) }
    @Test fun multipleTerms() { assertEquals(listOf("unhcr-protection-pl"), UnFormsCatalog.list("unhcr polsce").map { it.id }) }
    @Test fun noResults() { assertTrue(UnFormsCatalog.list("not-in-catalog").isEmpty()) }
    @Test fun distinctMechanismsSharedPortal() {
        assertEquals(UnFormsCatalog.officialUri("ohchr-treaty"),UnFormsCatalog.officialUri("ohchr-hrc"))
        assertEquals(3,UnFormsCatalog.list().count { it.url=="https://complaints.ohchr.org/" })
    }
}
