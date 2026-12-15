// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.medical.icf

import org.junit.Assert.*
import org.junit.Test

class IcfObservationDraftTest {
    @Test fun categorySyntaxAndComponents() {
        val components = mapOf('b' to IcfComponent.BODY_FUNCTIONS, 's' to IcfComponent.BODY_STRUCTURES,
            'd' to IcfComponent.ACTIVITIES_AND_PARTICIPATION, 'e' to IcfComponent.ENVIRONMENTAL_FACTORS)
        for ((prefix, component) in components) {
            for (number in listOf(100, 999, 1000, 9999, 10000, 99999)) {
                val text = "$prefix$number"
                val ref = requireNotNull(IcfCategoryReference.parse(" ${text.uppercase(java.util.Locale.ROOT)} "))
                assertEquals(text, ref.code)
                assertEquals(component, ref.component)
            }
        }
    }

    @Test fun rejectsChaptersCombinedQualifiersAndMalformedReferences() {
        listOf("", "b1", "d12", "s012", "e100000", "p110", "a110", "d450.2", "e150+2",
            "b12x", "d４５０", "b110\n", "s110\u0000", " ".repeat(17)).forEach {
            assertNull(IcfCategoryReference.parse(it))
        }
    }

    @Test fun manualNotesAndSourcesRemainSeparate() {
        val ref = requireNotNull(IcfCategoryReference.parse("d450"))
        val draft = IcfObservationDraft(ref, IcfObservationSource.SELF_REPORT,
            "syntetyczny opis\nwiersz 2", "notatka do oceny")
        assertEquals("syntetyczny opis\nwiersz 2", draft.note)
        assertEquals("notatka do oceny", draft.qualifierNote)
        assertEquals(IcfObservationSource.SELF_REPORT, draft.source)
        assertNull(IcfObservationDraft(ref, IcfObservationSource.DIRECT_OBSERVATION, "test").qualifierNote)
        assertFalse(draft.toString().contains(draft.note))
    }

    @Test fun notesAreBoundedWithoutSilentTruncation() {
        val ref = requireNotNull(IcfCategoryReference.parse("d450"))
        val max = IcfObservationDraft(ref, IcfObservationSource.RECORD_REVIEW, "x".repeat(4000), "x".repeat(120))
        assertEquals(4000, max.note.length)
        assertEquals(120, max.qualifierNote!!.length)
        listOf("", " ", "x".repeat(4001), "a\u0000b", "a\u0085b").forEach { note ->
            assertThrows(IllegalArgumentException::class.java) {
                IcfObservationDraft(ref, IcfObservationSource.SELF_REPORT, note)
            }
        }
        listOf("", " ", "x".repeat(121), "a\nb", "a\u0000b").forEach { q ->
            assertThrows(IllegalArgumentException::class.java) {
                IcfObservationDraft(ref, IcfObservationSource.RECORD_REVIEW, "test", q)
            }
        }
    }
}
