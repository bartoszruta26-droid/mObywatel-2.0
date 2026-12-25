// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/**
 * Domain model for a multilingual international medical certificate.
 *
 * This model deliberately keeps source text and machine translations separate.
 * Persistence, remote translation and PDF generation are implemented by later
 * stages; no patient data is sent to a network provider from this model.
 */
internal const val INTERNATIONAL_MEDICAL_CERTIFICATE_ID = "international_medical_certificate"
internal const val INTERNATIONAL_MEDICAL_CERTIFICATE_SCHEMA_VERSION = 1

internal data class MedicalCertificateLanguage(
    val code: String,
    val englishName: String,
    val selectableAsSource: Boolean = true,
    val selectableAsTarget: Boolean = true
)

internal object MedicalCertificateLanguages {
    val supported: List<MedicalCertificateLanguage> = listOf(
        MedicalCertificateLanguage("en", "English"),
        MedicalCertificateLanguage("he", "Hebrew"),
        MedicalCertificateLanguage("de", "German"),
        MedicalCertificateLanguage("es", "Spanish"),
        MedicalCertificateLanguage("fr", "French"),
        MedicalCertificateLanguage("it", "Italian"),
        MedicalCertificateLanguage("pl", "Polish"),
        MedicalCertificateLanguage("bg", "Bulgarian"),
        MedicalCertificateLanguage("ro", "Romanian"),
        MedicalCertificateLanguage("nl", "Dutch"),
        MedicalCertificateLanguage("nl-BE", "Dutch (Belgium)"),
        MedicalCertificateLanguage("fr-BE", "French (Belgium)"),
        MedicalCertificateLanguage("de-BE", "German (Belgium)"),
        MedicalCertificateLanguage("pt", "Portuguese"),
        MedicalCertificateLanguage("sv", "Swedish")
    )

    fun find(code: String): MedicalCertificateLanguage? =
        supported.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }

    fun isRightToLeft(code: String): Boolean =
        code.substringBefore('-').equals("he", ignoreCase = true)

    fun normalizeOtherLanguage(codeOrName: String): String =
        codeOrName.trim().take(35)
}

internal enum class MedicalTranslationStatus {
    PENDING,
    MACHINE_TRANSLATED,
    REVIEWED,
    APPROVED,
    FAILED,
    STALE
}

internal data class MedicalFieldTranslation(
    val fieldKey: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val sourceText: String,
    val translatedText: String,
    val status: MedicalTranslationStatus,
    val providerId: String? = null,
    val translatedAtEpochMillis: Long? = null,
    val reviewer: String? = null
)

internal enum class MedicalImagingModality(val label: String) {
    X_RAY("X-ray"),
    MRI("MRI"),
    CT("CT"),
    ULTRASOUND("Ultrasound"),
    OTHER("Other")
}

internal data class MedicalImagingStudy(
    val id: String,
    val modality: MedicalImagingModality,
    val bodyRegion: String = "",
    val studyDate: String = "",
    val facility: String = "",
    val indication: String = "",
    val technique: String = "",
    val contrast: String = "",
    val findings: String = "",
    val impression: String = "",
    val radiologistName: String = "",
    val reportNumber: String = "",
    val attachmentIds: List<String> = emptyList()
)

internal data class MedicalCertificateSignatureReferences(
    val patientHandwrittenScanId: String? = null,
    val clinicianHandwrittenScanId: String? = null,
    val medicalSealScanId: String? = null
)

internal data class InternationalMedicalCertificate(
    val schemaVersion: Int = INTERNATIONAL_MEDICAL_CERTIFICATE_SCHEMA_VERSION,
    val documentNumber: String = "",
    val sourceLanguage: String = "en",
    val otherSourceLanguage: String = "",
    val targetLanguages: Set<String> = emptySet(),
    val sourceFields: Map<String, String> = emptyMap(),
    val translations: List<MedicalFieldTranslation> = emptyList(),
    val imagingStudies: List<MedicalImagingStudy> = emptyList(),
    val signatures: MedicalCertificateSignatureReferences = MedicalCertificateSignatureReferences()
) {
    fun translationsFor(targetLanguage: String): List<MedicalFieldTranslation> =
        translations.filter { it.targetLanguage.equals(targetLanguage, ignoreCase = true) }

    fun hasCurrentTranslation(fieldKey: String, targetLanguage: String): Boolean =
        translations.any {
            it.fieldKey == fieldKey &&
                it.targetLanguage.equals(targetLanguage, ignoreCase = true) &&
                it.sourceText == sourceFields[fieldKey] &&
                it.status in setOf(MedicalTranslationStatus.MACHINE_TRANSLATED,
                    MedicalTranslationStatus.REVIEWED, MedicalTranslationStatus.APPROVED)
        }

    fun withUpdatedSourceField(fieldKey: String, value: String): InternationalMedicalCertificate {
        require(fieldKey.matches(Regex("[A-Za-z][A-Za-z0-9_]{0,63}"))) {
            "Invalid medical certificate field key."
        }
        val updated = sourceFields + (fieldKey to value)
        val invalidated = translations.map { translation ->
            if (translation.fieldKey == fieldKey && translation.sourceText != value) {
                translation.copy(status = MedicalTranslationStatus.STALE)
            } else translation
        }
        return copy(sourceFields = updated, translations = invalidated)
    }

    fun validate(): List<String> = buildList {
        if (schemaVersion != INTERNATIONAL_MEDICAL_CERTIFICATE_SCHEMA_VERSION) {
            add("Unsupported medical certificate schema version.")
        }
        if (sourceLanguage.isBlank()) add("Original language is required.")
        if (sourceLanguage != "other" && MedicalCertificateLanguages.find(sourceLanguage) == null) {
            add("Original language is not supported.")
        }
        if (sourceLanguage == "other" && otherSourceLanguage.isBlank()) {
            add("Specify the original language.")
        }
        if (targetLanguages.any { MedicalCertificateLanguages.find(it) == null }) {
            add("A target language is blank or unsupported.")
        }
        if (translations.any { it.fieldKey !in sourceFields }) {
            add("A translation references a field absent from the source document.")
        }
        val imagingIds = imagingStudies.map { it.id }
        if (imagingIds.any { !it.matches(Regex("[A-Za-z0-9_.:-]{1,96}")) }) {
            add("Every imaging study requires a valid stable identifier.")
        }
        if (imagingIds.size != imagingIds.toSet().size) {
            add("Imaging study identifiers must be unique.")
        }
        if (imagingStudies.any { !isValidMedicalStudyDate(it.studyDate) }) {
            add("An imaging study contains an invalid examination date.")
        }
        if (imagingStudies.any { study ->
                study.attachmentIds.any { !it.matches(Regex("[A-Za-z0-9-]{1,64}")) } ||
                    study.attachmentIds.size != study.attachmentIds.toSet().size
            }) {
            add("Imaging study attachment identifiers are invalid or duplicated.")
        }
    }
}

/** Implementations must request explicit consent before transmitting clinical data externally. */
internal interface MedicalTranslationProvider {
    val providerId: String
    suspend fun translate(
        text: String,
        sourceLanguage: String,
        targetLanguage: String
    ): String
}

/**
 * Rejects a translated value that is empty or is actually the field caption.
 * This guards against accidentally putting a translated label into clinical data.
 */
internal fun isValidMedicalCertificateValueTranslation(
    sourceValue: String,
    translatedValue: String,
    fieldLabel: String
): Boolean =
    sourceValue.isNotBlank() &&
        translatedValue.isNotBlank() &&
        !translatedValue.trim().equals(fieldLabel.trim(), ignoreCase = true) &&
        medicalDiagnosisCodes(sourceValue) == medicalDiagnosisCodes(translatedValue) &&
        medicalFunctionalCodes(sourceValue) == medicalFunctionalCodes(translatedValue) &&
        medicalNumericValues(sourceValue) == medicalNumericValues(translatedValue) &&
        medicalMeasuredValues(sourceValue) == medicalMeasuredValues(translatedValue)

// Keep each recognized unit attached to its original numeric magnitude.
private fun medicalMeasuredValues(value: String): Map<String, Int> =
    Regex("""(?<![\p{L}\p{N}])([+\-−]?[0-9]+(?:[.,][0-9]+)?)\s*(mmol/l|mg/dl|mmHg|µg|μg|mcg|mg|kg|mL|ml|IU|g|l)(?![\p{L}\p{N}])""")
        .findAll(value)
        .groupingBy {
            val magnitude = it.groupValues[1].replace(',', '.').replace('−', '-')
            val unit = when (it.groupValues[2]) {
                "µg", "μg", "mcg" -> "mcg"
                "mL" -> "ml"
                else -> it.groupValues[2]
            }
            "$magnitude|$unit"
        }
        .eachCount()

// Preserve numeric values while allowing decimal comma/point localization.
private fun medicalNumericValues(value: String): Map<String, Int> =
    Regex("""[0-9]+(?:[.,][0-9]+)?""")
        .findAll(value)
        .groupingBy { it.value.replace(',', '.') }
        .eachCount()

private fun medicalFunctionalCodes(value: String): Map<String, Int> =
    Regex("""(?<![\p{L}\p{N}])[bsde][0-9]{3,5}(?:\.[0-9]{1,3})?(?![\p{L}\p{N}])""")
        .findAll(value)
        .groupingBy { it.value }
        .eachCount()

// Compare complete ICD-style tokens, including multiplicity, rather than substrings.
private fun medicalDiagnosisCodes(value: String): Map<String, Int> =
    Regex("""(?<![\p{L}\p{N}])[A-Z][0-9]{2}(?:\.[0-9A-Z]{1,4})?(?![\p{L}\p{N}])""")
        .findAll(value)
        .groupingBy { it.value }
        .eachCount()
