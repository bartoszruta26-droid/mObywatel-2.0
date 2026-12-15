// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.medical.icf

import org.junit.Test

class IcfObservationFormFieldMatrixTest {
    @Test fun everyCombinationReportsExactlyTheInvalidFields() {
        val codes = listOf("d450" to true, " B110 " to true, "d1" to false, "d450.2" to false, "" to false)
        val sources = listOf(null, IcfObservationSource.SELF_REPORT,
            IcfObservationSource.DIRECT_OBSERVATION, IcfObservationSource.RECORD_REVIEW)
        val notes = listOf("a" to true, "a\n\tb" to true, " " to false, "" to false,
            "a\u0000b" to false, "a".repeat(4000) to true, "a".repeat(4001) to false)
        val qualifiers = listOf("" to true, "manual" to true, " " to false, "a\nb" to false,
            "a\u0000b" to false, "a".repeat(120) to true, "a".repeat(121) to false)
        var cases = 0
        for ((code, codeValid) in codes) for (source in sources) {
            for ((note, noteValid) in notes) for ((qualifier, qualifierValid) in qualifiers) {
                val expected = mutableSetOf<IcfObservationField>()
                if (!codeValid) expected.add(IcfObservationField.CATEGORY)
                if (source == null) expected.add(IcfObservationField.SOURCE)
                if (!noteValid) expected.add(IcfObservationField.NOTE)
                if (!qualifierValid) expected.add(IcfObservationField.QUALIFIER_NOTE)
                val form = IcfObservationForm(code, source, note, qualifier)
                repeat(2) {
                    when (val result = form.validate()) {
                        is IcfObservationFormResult.Ready -> {
                            check(expected.isEmpty())
                            check(result.draft.source == source)
                            check(result.draft.note == note)
                            check(result.draft.qualifierNote == qualifier.takeIf(String::isNotEmpty))
                        }
                        is IcfObservationFormResult.Invalid -> check(result.fields == expected)
                    }
                }
                check(form.categoryText == code && form.source == source &&
                    form.note == note && form.qualifierNote == qualifier)
                cases++
            }
        }
        check(cases == 980)
    }
}
