// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.medical.icf

internal enum class IcfObservationField { CATEGORY, SOURCE, NOTE, QUALIFIER_NOTE }

/** Validation for a local editor. No codebook lookup or clinical inference. */
internal class IcfObservationForm(
    val categoryText: String = "",
    val source: IcfObservationSource? = null,
    val note: String = "",
    val qualifierNote: String = ""
) {
    fun validate(): IcfObservationFormResult {
        val errors = mutableSetOf<IcfObservationField>()
        val category = IcfCategoryReference.parse(categoryText)
        if (category == null) errors.add(IcfObservationField.CATEGORY)
        if (source == null) errors.add(IcfObservationField.SOURCE)
        if (note.length !in 1..4000 || note.isBlank() ||
            note.any { Character.isISOControl(it) && it != '\n' && it != '\r' && it != '\t' }) {
            errors.add(IcfObservationField.NOTE)
        }
        // An empty field means absent; nonempty invalid input is not silently discarded.
        val qualifier = qualifierNote.takeIf { it.isNotEmpty() }
        if (qualifier != null && (qualifier.length > 120 || qualifier.isBlank() ||
            qualifier.any { Character.isISOControl(it) })) {
            errors.add(IcfObservationField.QUALIFIER_NOTE)
        }
        if (errors.isNotEmpty()) return IcfObservationFormResult.Invalid(errors.toSet())
        return IcfObservationFormResult.Ready(IcfObservationDraft(
            requireNotNull(category), requireNotNull(source), note, qualifier
        ))
    }
}

internal sealed interface IcfObservationFormResult {
    class Ready(val draft: IcfObservationDraft) : IcfObservationFormResult
    class Invalid(val fields: Set<IcfObservationField>) : IcfObservationFormResult
}
