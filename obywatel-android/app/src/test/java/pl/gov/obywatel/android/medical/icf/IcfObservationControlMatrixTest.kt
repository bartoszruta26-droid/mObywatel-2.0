// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.medical.icf

import org.junit.Test

class IcfObservationControlMatrixTest {
    @Test fun allIsoControlsFollowFieldSpecificRules() {
        val category = requireNotNull(IcfCategoryReference.parse("d450"))
        val controls = (0..159).map(Int::toChar).filter { Character.isISOControl(it) }
        check(controls.size == 65)
        for (control in controls) {
            val note = "a${control}b"
            check(IcfCategoryReference.parse("d4${control}50") == null)
            val observation = runCatching { IcfObservationDraft(category, IcfObservationSource.SELF_REPORT, note) }
            check(observation.isSuccess == (control in listOf('\n', '\r', '\t')))
            observation.getOrNull()?.let { check(it.note == note) }
            check(runCatching { IcfObservationDraft(category, IcfObservationSource.SELF_REPORT, "fixture", note) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun syntacticCategoryRangesRetainAsciiCodes() {
        for ((prefix, component) in listOf(
            'b' to IcfComponent.BODY_FUNCTIONS,
            's' to IcfComponent.BODY_STRUCTURES,
            'd' to IcfComponent.ACTIVITIES_AND_PARTICIPATION,
            'e' to IcfComponent.ENVIRONMENTAL_FACTORS
        )) {
            for (number in 100..99999) {
                val code = "$prefix$number"
                val parsed = requireNotNull(IcfCategoryReference.parse(code))
                check(parsed.code == code && parsed.component == component)
            }
        }
    }

    @Test fun invalidNotesDoNotAppearInValidationMessages() {
        val category = requireNotNull(IcfCategoryReference.parse("d450"))
        val fixture = "SYNTHETIC-NOTE-ONLY\u0000"
        val noteError = runCatching { IcfObservationDraft(category, IcfObservationSource.SELF_REPORT, fixture) }.exceptionOrNull()
        val qualifierError = runCatching { IcfObservationDraft(category, IcfObservationSource.SELF_REPORT, "fixture", fixture) }.exceptionOrNull()
        for (error in listOf(noteError, qualifierError)) {
            check(error is IllegalArgumentException)
            check(!error.message.orEmpty().contains("SYNTHETIC-NOTE-ONLY"))
        }
    }
}
