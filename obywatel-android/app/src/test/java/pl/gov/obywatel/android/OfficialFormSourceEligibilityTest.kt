// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class OfficialFormSourceEligibilityTest {
    private val source = OfficialFormDraftAdapter.template("source", listOf("Status", "Imię", "Nazwisko"))
    private val target = OfficialFormDraftAdapter.template("target", listOf("Nazwisko", "Imię", "Opis"))

    @Test
    fun storedDefaultsAndBlankNamesAreNotSourcesButAnEnteredNameIs() {
        val defaultsOnly = mapOf("f0" to "Projekt / do weryfikacji")
        for (values in listOf(defaultsOnly, defaultsOnly + ("f1" to ""), defaultsOnly + ("f1" to " \t "))) {
            assertFalse(OfficialFormDraftAdapter.hasNameProposal(source, values, target, emptyMap()))
            assertNull(OfficialFormDraftAdapter.proposeNames(source, values, target, emptyMap()))
        }

        val enteredName = defaultsOnly + ("f1" to "Ala")
        assertTrue(OfficialFormDraftAdapter.hasNameProposal(source, enteredName, target, emptyMap()))
        val proposal = requireNotNull(OfficialFormDraftAdapter.proposeNames(source, enteredName, target, emptyMap()))
        assertEquals(listOf("field_1"), proposal.fields.map { it.fieldId })
        assertEquals(listOf("Ala"), proposal.fields.map { it.value })
        assertEquals(setOf("source"), proposal.selectedSourceDocumentIds)
        assertEquals(mapOf("f0" to "Projekt / do weryfikacji", "f1" to "Ala"), enteredName)
    }

    @Test
    fun theTargetItselfAndAmbiguousSourceOrTargetLabelsAreExcluded() {
        val values = mapOf("f1" to "Ala")
        assertFalse(OfficialFormDraftAdapter.hasNameProposal(source, values, source, emptyMap()))
        assertNull(OfficialFormDraftAdapter.proposeNames(source, values, source, emptyMap()))

        val uniqueSource = OfficialFormDraftAdapter.template("unique_source", listOf("Imię"))
        val uniqueTarget = OfficialFormDraftAdapter.template("unique_target", listOf("Imię"))
        val duplicateSource = OfficialFormDraftAdapter.template("duplicate_source", listOf("Imię", "Imię"))
        val duplicateTarget = OfficialFormDraftAdapter.template("duplicate_target", listOf("Imię", "Imię"))
        val names = mapOf("f0" to "Ala", "f1" to "Anna")
        assertFalse(OfficialFormDraftAdapter.hasNameProposal(duplicateSource, names, uniqueTarget, emptyMap()))
        assertNull(OfficialFormDraftAdapter.proposeNames(duplicateSource, names, uniqueTarget, emptyMap()))
        assertFalse(OfficialFormDraftAdapter.hasNameProposal(uniqueSource, names, duplicateTarget, emptyMap()))
        assertNull(OfficialFormDraftAdapter.proposeNames(uniqueSource, names, duplicateTarget, emptyMap()))
    }

    @Test
    fun eligibilityTracksCurrentTargetValuesWithoutOverwritingOccupiedOrUnrelatedFields() {
        val sourceValues = mapOf("f1" to "Ala", "f2" to "Testowa")
        val local = mutableMapOf("f0" to "Nazwisko własne", "f2" to "Opis roboczy")
        val original = local.toMap()
        assertTrue(OfficialFormDraftAdapter.hasNameProposal(source, sourceValues, target, local))
        val proposal = requireNotNull(OfficialFormDraftAdapter.proposeNames(source, sourceValues, target, local))
        assertEquals(listOf("field_1"), proposal.fields.map { it.fieldId })
        assertEquals(original, local)

        local["f1"] = "Wpisane imię"
        assertFalse(OfficialFormDraftAdapter.hasNameProposal(source, sourceValues, target, local))
        assertNull(OfficialFormDraftAdapter.proposeNames(source, sourceValues, target, local))
        // A space is an existing target value under the current no-overwrite rule.
        local["f1"] = " "
        assertFalse(OfficialFormDraftAdapter.hasNameProposal(source, sourceValues, target, local))
        local["f1"] = ""
        assertTrue(OfficialFormDraftAdapter.hasNameProposal(source, sourceValues, target, local))
        local.remove("f1")
        assertTrue(OfficialFormDraftAdapter.hasNameProposal(source, sourceValues, target, local))
        assertEquals(original, local)
    }

    @Test
    fun targetLimitsRejectOversizedNamesWhileAllowingAnotherUsableFieldAndTheBoundary() {
        val namedSource = OfficialFormDraftAdapter.template("named_source", listOf("Imię", "Nazwisko"))
        val ordinaryTarget = OfficialFormDraftAdapter.template("limited_target", listOf("Imię", "Nazwisko"))
        val limitedTarget = ordinaryTarget.copy(fields = ordinaryTarget.fields.mapIndexed { index, field ->
            field.copy(maxLength = if (index == 0) 3 else 8)
        })
        val partial = mapOf("f0" to "Alicja", "f1" to "Testowa")
        assertTrue(OfficialFormDraftAdapter.hasNameProposal(namedSource, partial, limitedTarget, emptyMap()))
        val proposal = requireNotNull(OfficialFormDraftAdapter.proposeNames(namedSource, partial, limitedTarget, emptyMap()))
        assertEquals(listOf("field_1"), proposal.fields.map { it.fieldId })
        assertEquals(listOf("Testowa"), proposal.fields.map { it.value })

        val oversized = partial + ("f1" to "Testowska")
        assertFalse(OfficialFormDraftAdapter.hasNameProposal(namedSource, oversized, limitedTarget, emptyMap()))
        assertNull(OfficialFormDraftAdapter.proposeNames(namedSource, oversized, limitedTarget, emptyMap()))
        val boundary = mapOf("f0" to "Ola")
        assertTrue(OfficialFormDraftAdapter.hasNameProposal(namedSource, boundary, limitedTarget, emptyMap()))
        assertEquals("Ola", requireNotNull(OfficialFormDraftAdapter.proposeNames(
            namedSource, boundary, limitedTarget, emptyMap()
        )).fields.single().value)
    }
}
