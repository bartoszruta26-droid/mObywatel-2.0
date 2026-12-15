// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test

class UnFormsCatalogTest {
    @Test fun fourteenDistinctEntries() {
        val entries = UnFormsCatalog.list()
        assertEquals(14, entries.size)
        assertEquals(14, entries.map { it.id }.toSet().size)
    }
    @Test fun allLinksHttpsAndKnownHosts() {
        val hosts = setOf("complaints.ohchr.org","spsubmission.ohchr.org","www.un.org","indico.un.org","help.unhcr.org","www.who.int","www.ohchr.org","ecosoc.un.org")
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
    @Test fun multipleTerms() { assertEquals(setOf("unhcr-protection-pl","unhcr-legal-pl"), UnFormsCatalog.list("unhcr polsce").map { it.id }.toSet()) }
    @Test fun noResults() { assertTrue(UnFormsCatalog.list("not-in-catalog").isEmpty()) }
    @Test fun distinctMechanismsSharedPortal() {
        assertEquals(UnFormsCatalog.officialUri("ohchr-treaty"),UnFormsCatalog.officialUri("ohchr-hrc"))
        assertEquals(3,UnFormsCatalog.list().count { it.url=="https://complaints.ohchr.org/" })
    }
    @Test fun referenceOnlyNeverListedAsSubmission() {
        assertEquals(listOf("ecosoc-questionnaire"),UnFormsCatalog.list(kind=UnFormKind.REFERENCE_ONLY).map { it.id })
        assertFalse(UnFormsCatalog.list(kind=UnFormKind.SUBMISSION_PORTAL).any { it.id=="ecosoc-questionnaire" })
    }
    @Test fun modelFormIsSeparate() {
        assertEquals("ohchr-crc-model",UnFormsCatalog.list(kind=UnFormKind.MODEL_FORM).single().id)
    }
    @Test fun combinedFilter() { assertTrue(UnFormsCatalog.list("WHO",UnFormKind.MODEL_FORM).isEmpty()) }
    @Test fun referencePdfUrlRetainsEscapes() {
        assertTrue(requireNotNull(UnFormsCatalog.officialUri("ecosoc-questionnaire")).toASCIIString().contains("%20"))
    }

}
