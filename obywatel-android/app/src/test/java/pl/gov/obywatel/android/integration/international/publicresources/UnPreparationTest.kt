// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test
class UnPreparationTest {
    @Test fun sixGuidesAndThirtyUniqueTasks() {
        val guides=UnPreparationCatalog.guides
        assertEquals(6,guides.size)
        assertEquals(30,guides.flatMap { it.tasks }.map { it.id }.toSet().size)
    }
    @Test fun unknownGuideRejected() { assertNull(UnPreparationProgress.start("unknown")) }
    @Test fun toggleAndUntoggle() {
        val start=requireNotNull(UnPreparationProgress.start("ngo"))
        val next=start.toggle("ngo-1")
        assertTrue("ngo-1" in next.checked)
        assertEquals(start,next.toggle("ngo-1"))
    }
    @Test fun wrongGuideTaskIgnored() {
        val start=requireNotNull(UnPreparationProgress.start("ngo"))
        assertEquals(start,start.toggle("event-1"))
    }
    @Test fun originalUnchangedAndClear() {
        val start=requireNotNull(UnPreparationProgress.start("ngo"))
        assertEquals(emptySet<String>(),start.checked)
        assertEquals(start,start.toggle("ngo-1").clear())
    }
    @Test fun allChecksAreOnlyLocalProgress() {
        val start=requireNotNull(UnPreparationProgress.start("ngo"))
        val done=UnPreparationCatalog.find("ngo")!!.tasks.fold(start) { p,t -> p.toggle(t.id) }
        assertEquals(5,done.checked.size)
        assertEquals(5,done.total)
    }
    @Test fun switchingPreservesIndependentProgress() {
        val a=UnPreparationSession.empty().select("ngo").toggle("ngo-1")
        val b=a.select("crc").toggle("crc-2")
        assertEquals(1,b.count("ngo"))
        assertEquals(1,b.count("crc"))
        assertEquals(setOf("ngo-1"),b.select("ngo").current!!.checked)
    }
    @Test fun invalidSelectionPreservesState() {
        val a=UnPreparationSession.empty().select("who-cso")
        assertEquals(a,a.select("invalid"))
    }
    @Test fun clearCurrentDoesNotEraseOthers() {
        val a=UnPreparationSession.empty().select("ngo").toggle("ngo-1").select("event").toggle("event-1").clearCurrent()
        assertEquals(1,a.count("ngo"))
        assertEquals(0,a.count("event"))
    }
    @Test fun clearAllReturnsEmpty() {
        assertEquals(UnPreparationSession.empty(),UnPreparationSession.empty().select("crc").toggle("crc-1").clearAll())
    }
    @Test fun toggleWithoutSelectionIsNoop() { assertEquals(UnPreparationSession.empty(),UnPreparationSession.empty().toggle("ngo-1")) }

}
