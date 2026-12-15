// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.medical.icf

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class IcfObservationFormTest {
    @Test fun emptyFormReportsAllRequiredFields() {
        val result = IcfObservationForm().validate() as IcfObservationFormResult.Invalid
        assertEquals(setOf(IcfObservationField.CATEGORY, IcfObservationField.SOURCE,
            IcfObservationField.NOTE), result.fields)
    }

    @Test fun nonemptyInvalidOptionalFieldIsNotSilentlyDiscarded() {
        val result = IcfObservationForm("d450", IcfObservationSource.SELF_REPORT, "test", " ")
            .validate() as IcfObservationFormResult.Invalid
        assertEquals(setOf(IcfObservationField.QUALIFIER_NOTE), result.fields)
    }

    @Test fun formValidationAgreesWithDraftConstructor() {
        val random = Random(20261215)
        val codes = listOf("", "d450", " B110 ", "b1", "d450.2", "e150", "s750", "a100", "b110\n")
        val sources = listOf(null, IcfObservationSource.SELF_REPORT,
            IcfObservationSource.DIRECT_OBSERVATION, IcfObservationSource.RECORD_REVIEW)
        val notes = listOf("", " ", "x", "x\n", "x\u0000", "x".repeat(4000), "x".repeat(4001))
        val qualifiers = listOf("", " ", "x", "x\n", "x\u0000", "x".repeat(120), "x".repeat(121))
        repeat(10000) {
            val code = codes.random(random)
            val source = sources.random(random)
            val note = notes.random(random)
            val qualifier = qualifiers.random(random)
            val result = IcfObservationForm(code, source, note, qualifier).validate()
            val reference = runCatching {
                IcfObservationDraft(requireNotNull(IcfCategoryReference.parse(code)),
                    requireNotNull(source), note, qualifier.takeIf { it.isNotEmpty() })
            }.getOrNull()
            when (result) {
                is IcfObservationFormResult.Ready -> {
                    val expected = requireNotNull(reference)
                    assertEquals(expected.category.code, result.draft.category.code)
                    assertEquals(expected.source, result.draft.source)
                    assertEquals(note, result.draft.note)
                    assertEquals(expected.qualifierNote, result.draft.qualifierNote)
                }
                is IcfObservationFormResult.Invalid -> {
                    assertNull(reference)
                    assertTrue(result.fields.isNotEmpty())
                }
            }
        }
    }
}
