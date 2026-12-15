// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test
class UnPreparationTest {
    @Test fun fourGuidesAndTwentyUniqueTasks() {
        val guides=UnPreparationCatalog.guides
        assertEquals(4,guides.size)
        assertEquals(20,guides.flatMap { it.tasks }.map { it.id }.toSet().size)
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
}
