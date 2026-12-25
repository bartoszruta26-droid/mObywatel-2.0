// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForeignPrescriptionTest {
    @Test
    fun medicineNameMayBeInternationalNameOrTradeName() {
        val complete = foreignPrescriptionRequiredFieldKeys.associate { "fpr_$it" to "value" } +
            mapOf("fpr_issueDate" to "2026-11-16", "fpr_medicineBrand" to "Example brand", "fpr_prescriberContact" to "+55 11 3812-1157")
        assertTrue(missingForeignPrescriptionFields(complete).isEmpty())

        val withoutEitherName = complete - "fpr_medicineBrand"
        assertTrue(missingForeignPrescriptionFields(withoutEitherName).contains("medicineInn"))
    }

    @Test
    fun requiredPrescriptionFieldsAreReportedWhenBlankOrMissing() {
        val missing = missingForeignPrescriptionFields(
            mapOf("fpr_patientName" to " ", "fpr_medicineInn" to "Example INN")
        )
        assertTrue(missing.contains("patientName"))
        assertTrue(missing.contains("patientAddress"))
        assertTrue(missing.contains("prescriberName"))
        assertFalse(missing.contains("medicineInn"))
        assertFalse(missing.contains("prescriberAddress")) // § 15 does not make practice address a mandatory item.
    }

    @Test
    fun prescriberContactIsRequiredButPracticeAddressIsOptional() {
        val complete = foreignPrescriptionRequiredFieldKeys.associate { "fpr_$it" to "value" } +
            mapOf("fpr_issueDate" to "2026-11-16", "fpr_medicineInn" to "Example INN", "fpr_prescriberContact" to "doctor@example.org")
        assertTrue(missingForeignPrescriptionFields(complete).isEmpty())

        val withoutContact = complete - "fpr_prescriberContact"
        assertTrue(missingForeignPrescriptionFields(withoutContact).contains("prescriberContact"))
        assertFalse(missingForeignPrescriptionFields(complete - "fpr_prescriberAddress").contains("prescriberAddress"))
    }

    @Test
    fun prescriberContactMustBeAnEmailOrInternationalPhoneNumber() {
        assertTrue(isValidForeignPrescriptionContact("doctor@example.org"))
        assertTrue(isValidForeignPrescriptionContact("+55 11 3812-1157"))
        assertFalse(isValidForeignPrescriptionContact("3812-1157"))
        assertFalse(isValidForeignPrescriptionContact("doctor@"))
        assertFalse(isValidForeignPrescriptionContact(""))
    }

    @Test
    fun isoDateInputAutomaticallyInsertsSeparators() {
        assertEquals("2026-", formatIsoDateInput("2026"))
        assertEquals("2026-11-", formatIsoDateInput("202611"))
        assertEquals("2026-11-16", formatIsoDateInput("20261116"))
        assertEquals("2026-11-16", formatIsoDateInput("2026-11-16"))
        assertEquals("2026-11-16", formatIsoDateInput("2026/11/16"))
        assertEquals("2026-11-1", formatIsoDateInput("2026111"))
        assertEquals("2026-11-16", formatIsoDateInput("20261116999"))
    }

    @Test
    fun polishPrescriptionLabelsCoverAllFieldsAndPrescriberSummary() {
        assertEquals("Pełne imię i nazwisko pacjenta", foreignPrescriptionPolishLabel("patientName"))
        assertEquals("Pełne imię i nazwisko osoby przepisującej", foreignPrescriptionPolishLabel("prescriberName"))
        assertEquals("Dawka", foreignPrescriptionPolishLabel("medicineStrength"))
        assertEquals("Dawkowanie i sposób stosowania", foreignPrescriptionPolishLabel("medicineDosage"))
        assertEquals("Numer prawa wykonywania zawodu / numer w rejestrze", foreignPrescriptionPolishLabel("prescriberRegister"))
        assertEquals(null, foreignPrescriptionPolishLabel("unknown"))
    }

    @Test
    fun issueDateMustBeARealIsoCalendarDate() {
        assertTrue(isValidForeignPrescriptionIssueDate("2024-02-29"))
        assertTrue(isValidForeignPrescriptionIssueDate("2026-11-16"))
        assertFalse(isValidForeignPrescriptionIssueDate("2023-02-29"))
        assertFalse(isValidForeignPrescriptionIssueDate("2026-13-01"))
        assertFalse(isValidForeignPrescriptionIssueDate("16-11-2026"))
        assertFalse(isValidForeignPrescriptionIssueDate("2026-11-16-extra"))
        assertFalse(isValidForeignPrescriptionIssueDate(""))
    }

    @Test
    fun machineTranslationMustContainTheTranslatedFieldValue() {
        assertTrue(isValidMedicalCertificateValueTranslation("500 mg", "500 mg", "Strength"))
        assertFalse(isValidMedicalCertificateValueTranslation("500 mg", "Strength", "Strength"))
        assertFalse(isValidMedicalCertificateValueTranslation("500 mg", " ", "Strength"))
        assertFalse(isValidMedicalCertificateValueTranslation(" ", "moc", "Strength"))
    }

    @Test
    fun foreignPrescriptionHasItsOwnSpecializedDocumentRoute() {
        val route = DocumentRouteRegistry.find(FOREIGN_PRESCRIPTION_ID)
        assertEquals(DocumentRouteType.SPECIALIZED, route?.type)
        assertEquals("foreign_prescription", route?.destination)
        assertEquals("Służba zdrowotna", documentVisibilityGroup(FOREIGN_PRESCRIPTION_ID))
        assertTrue(documentDisplayOptions.any { it.first == FOREIGN_PRESCRIPTION_ID })
        assertEquals("hidden", defaultDocumentPlacements[FOREIGN_PRESCRIPTION_ID])
    }

    @Test
    fun staticLabelsCoverEverySupportedLanguage() {
        val keys = listOf("patientName", "patientAddress", "medicineInn", "medicineBrand",
            "medicineForm", "medicineStrength", "medicineQuantity", "medicineDosage",
            "issueDate", "prescriberName", "prescriberQualifications", "prescriberSpecialty",
            "prescriberPractice", "prescriberContact", "prescriberAddress", "prescriberCountry", "prescriberRegister")
        MedicalCertificateLanguages.supported.forEach { language ->
            keys.forEach { key ->
                val label = foreignPrescriptionLabel(key, language.code)
                assertFalse(label.isNullOrBlank())
                if (language.code != "en") assertFalse(label == foreignPrescriptionLabel(key, "en"))
            }
        }
        assertEquals("Nome completo do paciente", foreignPrescriptionLabel("patientName", "pt"))
        assertEquals("Pełne imię i nazwisko pacjenta", foreignPrescriptionLabel("patientName", "pl"))
        assertEquals(foreignPrescriptionLabel("patientName", "fr"), foreignPrescriptionLabel("patientName", "fr-BE"))
        assertEquals(null, foreignPrescriptionLabel("unknown", "pt"))
    }

    @Test
    fun defaultTranslationLanguagesAreSupported() {
        val codes = MedicalCertificateLanguages.supported.map { it.code }.toSet()
        assertTrue(codes.containsAll(setOf("pt", "pl")))
    }
}
