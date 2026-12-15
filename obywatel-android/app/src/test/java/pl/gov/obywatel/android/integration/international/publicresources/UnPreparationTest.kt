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

    @Test fun textSummaryIsExplicitlyOwnChecklist() {
        val p = requireNotNull(UnPreparationProgress.start("ngo"))
        val text = requireNotNull(UnPreparationReport.text(p))
        assertTrue(text.startsWith("Lista przygotowawcza — dokument własny"))
        assertTrue(text.contains("Sprawdzone: 0/5"))
        assertTrue(text.contains("nie jest potwierdzeniem"))
    }
    @Test fun selectedTaskOnly() {
        val p = requireNotNull(UnPreparationProgress.start("ngo")).toggle("ngo-2")
        val text = requireNotNull(UnPreparationReport.text(p))
        assertEquals(1,text.lines().count { it.startsWith("[x] ") })
        assertEquals(4,text.lines().count { it.startsWith("[ ] ") })
        assertTrue(text.contains("[x] Sprawdzono dokumenty rejestrowe oraz statut"))
    }
    @Test fun outputDeterministic() {
        val p = requireNotNull(UnPreparationProgress.start("crc"))
        assertEquals(UnPreparationReport.text(p.toggle("crc-1").toggle("crc-2")),
            UnPreparationReport.text(p.toggle("crc-2").toggle("crc-1")))
    }
    @Test fun reportExcludesOtherGuide() {
        val session = UnPreparationSession.empty().select("ngo").toggle("ngo-1").select("event")
        assertFalse(requireNotNull(UnPreparationReport.text(requireNotNull(session.current))).contains("dokumenty rejestrowe"))
    }
    @Test fun clearReturnsUncheckedSummary() {
        val p = requireNotNull(UnPreparationProgress.start("crc"))
        assertEquals(UnPreparationReport.text(p),UnPreparationReport.text(p.toggle("crc-3").clear()))
    }

    @Test fun combinedReportIncludesAllSixGuides() {
        val text = UnPreparationReport.all(UnPreparationSession.empty())
        assertTrue(text.contains("Sprawdzone: 0/30"))
        UnPreparationCatalog.guides.forEach { assertTrue(text.contains(it.title)) }
        assertEquals(30,text.lines().count { it.startsWith("[ ] ") })
    }
    @Test fun combinedReportCountsIndependentGuides() {
        val session = UnPreparationSession.empty().select("ngo").toggle("ngo-1").select("crc").toggle("crc-2")
        assertEquals(2,session.totalChecked())
        assertTrue(UnPreparationReport.all(session).contains("Sprawdzone: 2/30"))
        assertEquals(2,UnPreparationReport.all(session).lines().count { it.startsWith("[x] ") })
    }
    @Test fun remainingFilterDoesNotChangeProgress() {
        val progress = requireNotNull(UnPreparationProgress.start("ngo")).toggle("ngo-1")
        assertEquals(4,UnPreparationReport.visibleTasks(progress,true).size)
        assertEquals(5,UnPreparationReport.visibleTasks(progress,false).size)
        assertEquals(setOf("ngo-1"),progress.checked)
    }
    @Test fun allCheckedHasNoRemainingTasks() {
        val p = requireNotNull(UnPreparationProgress.start("ngo"))
        val done = UnPreparationCatalog.find("ngo")!!.tasks.fold(p) { a,t -> a.toggle(t.id) }
        assertTrue(UnPreparationReport.visibleTasks(done,true).isEmpty())
    }
    @Test fun combinedSummaryAfterReset() {
        val session = UnPreparationSession.empty().select("ngo").toggle("ngo-1")
        assertEquals(UnPreparationReport.all(UnPreparationSession.empty()),UnPreparationReport.all(session.clearAll()))
    }

    @Test fun exportWithoutSelectionIsUnavailable() {
        assertNull(UnPreparationTextExport.create(UnPreparationSession.empty(),false))
    }
    @Test fun exportSnapshotDoesNotChangeAfterEditing() {
        val session=UnPreparationSession.empty().select("ngo").toggle("ngo-1")
        val snapshot=requireNotNull(UnPreparationTextExport.create(session,false))
        assertEquals("onz-ngo-lista.txt",snapshot.fileName)
        assertTrue(snapshot.text.contains("Sprawdzone: 1/5"))
        val edited=requireNotNull(UnPreparationTextExport.create(session.toggle("ngo-2"),false))
        assertTrue(edited.text.contains("Sprawdzone: 2/5"))
        assertTrue(snapshot.text.contains("Sprawdzone: 1/5"))
    }
    @Test fun combinedExportUtf8() {
        val snapshot=requireNotNull(UnPreparationTextExport.create(UnPreparationSession.empty(),true))
        val out=java.io.ByteArrayOutputStream()
        assertTrue(snapshot.write { out })
        assertEquals(snapshot.text,out.toString("UTF-8"))
        assertTrue(out.toString("UTF-8").contains("Zbiorcza lista przygotowawcza"))
        assertEquals("onz-listy-przygotowawcze.txt",snapshot.fileName)
    }
    @Test fun exportReportsUnavailableStream() {
        val snapshot=requireNotNull(UnPreparationTextExport.create(UnPreparationSession.empty(),true))
        assertFalse(snapshot.write { null })
        assertFalse(snapshot.write { throw SecurityException() })
        assertFalse(snapshot.write { throw java.io.IOException() })
    }
    @Test fun exportClosesStreamOnFailure() {
        val snapshot=requireNotNull(UnPreparationTextExport.create(UnPreparationSession.empty(),true))
        var closed=false
        val stream=object:java.io.OutputStream() {
            override fun write(b:Int) { throw java.io.IOException() }
            override fun close() { closed=true }
        }
        assertFalse(snapshot.write { stream })
        assertTrue(closed)
    }

}
