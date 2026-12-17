// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.medical.icf

import org.junit.Test

class IcfObservationUnicodeTest {
    @Test fun malformedUtf16IsRejectedInBothFields() {
        val malformed = listOf("\uD800", "\uDC00", "a\uD800b", "\uDC00\uD800", "\uD800\uD800", "\uD800\uDC00\uDC00")
        for (text in malformed) {
            val note = IcfObservationForm("d450", IcfObservationSource.SELF_REPORT, text).validate()
            check(note is IcfObservationFormResult.Invalid && note.fields == setOf(IcfObservationField.NOTE))
            val qualifier = IcfObservationForm("d450", IcfObservationSource.SELF_REPORT, "valid", text).validate()
            check(qualifier is IcfObservationFormResult.Invalid && qualifier.fields == setOf(IcfObservationField.QUALIFIER_NOTE))
            val category = requireNotNull(IcfCategoryReference.parse("d450"))
            check(runCatching { IcfObservationDraft(category, IcfObservationSource.SELF_REPORT, text) }.exceptionOrNull() is IllegalArgumentException)
            check(runCatching { IcfObservationDraft(category, IcfObservationSource.SELF_REPORT, "valid", text) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun validUnicodeIsPreservedExactly() {
        for (text in listOf("Ła\u0301", "\uD83E\uDD8A", "a\uD800\uDC00b", "\uDBFF\uDFFF")) {
            val result = IcfObservationForm("d450", IcfObservationSource.SELF_REPORT, text, text).validate()
            check(result is IcfObservationFormResult.Ready)
            check(result.draft.note == text && result.draft.qualifierNote == text)
            check(String(text.toByteArray(Charsets.UTF_8), Charsets.UTF_8) == text)
        }
    }
}
