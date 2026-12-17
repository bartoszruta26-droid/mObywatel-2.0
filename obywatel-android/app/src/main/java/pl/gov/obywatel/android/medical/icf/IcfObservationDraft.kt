// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.medical.icf

import java.util.Locale

internal enum class IcfComponent {
    BODY_FUNCTIONS, BODY_STRUCTURES, ACTIVITIES_AND_PARTICIPATION, ENVIRONMENTAL_FACTORS
}

/** A syntactic category reference only. Membership and version require a WHO catalogue check. */
internal class IcfCategoryReference private constructor(
    val code: String,
    val component: IcfComponent
) {
    companion object {
        private val categoryPattern = Regex("[bsde][1-9][0-9]{2,4}")

        fun parse(raw: String): IcfCategoryReference? {
            if (raw.length > 16 || raw.any { Character.isISOControl(it) }) return null
            val code = raw.trim().lowercase(Locale.ROOT)
            if (!categoryPattern.matches(code)) return null
            val component = when (code.first()) {
                'b' -> IcfComponent.BODY_FUNCTIONS
                's' -> IcfComponent.BODY_STRUCTURES
                'd' -> IcfComponent.ACTIVITIES_AND_PARTICIPATION
                'e' -> IcfComponent.ENVIRONMENTAL_FACTORS
                else -> return null
            }
            return IcfCategoryReference(code, component)
        }
    }
}

internal enum class IcfObservationSource { DIRECT_OBSERVATION, SELF_REPORT, RECORD_REVIEW }

/** Private working note; no inferred qualifier, diagnosis, eligibility or authority decision. */
internal class IcfObservationDraft(
    val category: IcfCategoryReference,
    val source: IcfObservationSource,
    val note: String,
    val qualifierNote: String? = null
) {
    init {
        require(IcfObservationTextPolicy.isNoteValid(note)) {
            "Nieprawidłowa długość lub postać opisu obserwacji."
        }
        require(IcfObservationTextPolicy.isQualifierValid(qualifierNote)) {
            "Nieprawidłowa postać notatki o kwalifikatorze."
        }
    }

}

/** Shared syntactic validation for the local form and stored draft. */
internal object IcfObservationTextPolicy {
    fun isNoteValid(note: String): Boolean =
        note.length in 1..4000 && note.isNotBlank() && note.hasWellFormedUtf16() &&
            note.none { Character.isISOControl(it) && it != '\n' && it != '\r' && it != '\t' }

    fun isQualifierValid(note: String?): Boolean =
        note == null || (note.length in 1..120 && note.isNotBlank() && note.hasWellFormedUtf16() &&
            note.none { Character.isISOControl(it) })
    private fun String.hasWellFormedUtf16(): Boolean {
        var index = 0
        while (index < length) {
            val current = this[index++]
            if (current.isHighSurrogate()) {
                if (index >= length || !this[index].isLowSurrogate()) return false
                index++
            } else if (current.isLowSurrogate()) {
                return false
            }
        }
        return true
    }
}
