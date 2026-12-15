// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.time.LocalDate

/**
 * Workflow metadata for the international document catalogue.
 *
 * This metadata distinguishes an authority-issued original from a professional
 * certificate, a user-maintained record and an application. It deliberately
 * does not confer issuing authority on the app or its operator.
 */
internal enum class InternationalIssuerKind {
    HEALTH_PROFESSIONAL,
    HEALTH_INSURANCE_INSTITUTION,
    SOCIAL_SECURITY_INSTITUTION,
    PROFESSIONAL_AUTHORITY,
    EDUCATION_INSTITUTION,
    CIVIL_REGISTRY,
    COURT_OR_AUTHORITY,
    TRANSPORT_AUTHORITY,
    IMMIGRATION_AUTHORITY,
    VATICAN_CITY_STATE_AUTHORITY,
    HOLY_SEE_AUTHORITY,
    ECCLESIASTICAL_AUTHORITY,
    APOSTOLIC_NUNCIATURE,
    DOCUMENT_HOLDER
}

internal enum class InternationalDocumentMode {
    PROFESSIONAL_CERTIFICATE,
    PERSONAL_INFORMATION,
    AUTHORITY_APPLICATION,
    AUTHORITY_ISSUED_RECORD,
    EDUCATION_RECORD,
    HOLDER_MAINTAINED_RECORD
}

internal enum class InternationalWorkflowStatus {
    DRAFT,
    READY_FOR_REVIEW,
    SIGNED_BY_ISSUER,
    SUBMITTED_TO_AUTHORITY,
    ISSUED_BY_AUTHORITY,
    VERIFIED,
    EXPIRED,
    REJECTED
}

internal data class InternationalDocumentWorkflow(
    val documentId: String,
    val issuerKind: InternationalIssuerKind,
    val authorityLabel: String,
    val mode: InternationalDocumentMode,
    val requiresIssuerSignature: Boolean,
    val authorityIssuesOriginal: Boolean,
    val statusValues: Set<InternationalWorkflowStatus>
)

internal object InternationalDocumentWorkflowCatalog {
    private val commonStatuses = setOf(
        InternationalWorkflowStatus.DRAFT,
        InternationalWorkflowStatus.READY_FOR_REVIEW,
        InternationalWorkflowStatus.SIGNED_BY_ISSUER,
        InternationalWorkflowStatus.SUBMITTED_TO_AUTHORITY,
        InternationalWorkflowStatus.ISSUED_BY_AUTHORITY,
        InternationalWorkflowStatus.VERIFIED,
        InternationalWorkflowStatus.EXPIRED,
        InternationalWorkflowStatus.REJECTED
    )

    private fun spec(
        id: String,
        issuer: InternationalIssuerKind,
        authority: String,
        mode: InternationalDocumentMode,
        signature: Boolean = false,
        authorityOriginal: Boolean = mode == InternationalDocumentMode.AUTHORITY_ISSUED_RECORD
    ) = InternationalDocumentWorkflow(id, issuer, authority, mode, signature, authorityOriginal, commonStatuses)

    // These are user-authored preparations, never accreditation or an institutional original.
    private val unPreparatoryStatuses = setOf(
        InternationalWorkflowStatus.DRAFT,
        InternationalWorkflowStatus.READY_FOR_REVIEW,
        InternationalWorkflowStatus.SUBMITTED_TO_AUTHORITY
    )
    private fun preparation(id: String, recipient: String) = InternationalDocumentWorkflow(
        id, InternationalIssuerKind.DOCUMENT_HOLDER, recipient,
        InternationalDocumentMode.AUTHORITY_APPLICATION, false, false, unPreparatoryStatuses
    )
    val unPreparatoryIds = setOf(
        "un_ecosoc_consultative_status_application", "un_dgc_association_application",
        "un_event_adhoc_accreditation_request", "un_ecosoc_written_statement",
        "un_ecosoc_oral_statement_request", "ohchr_special_procedures_submission",
        "who_civil_society_engagement_request", "un_individual_civil_society_submission",
        "un_international_memorandum", "un_human_rights_submission"
    )
    private fun localRecord(id: String, source: String) = InternationalDocumentWorkflow(
        id, InternationalIssuerKind.DOCUMENT_HOLDER, source,
        InternationalDocumentMode.HOLDER_MAINTAINED_RECORD, false, false,
        setOf(InternationalWorkflowStatus.DRAFT, InternationalWorkflowStatus.READY_FOR_REVIEW)
    )
    val all: Map<String, InternationalDocumentWorkflow> = listOf(
        localRecord("un_charter_record", "Karta NZ — oficjalne źródło ONZ"),
        localRecord("un_official_document_record", "ODS / UN Digital Library"),
        localRecord("un_general_assembly_resolution", "Zgromadzenie Ogólne — źródło rezolucji"),
        localRecord("un_security_council_resolution", "Rada Bezpieczeństwa — źródło rezolucji"),
        localRecord("un_treaty_status_record", "UN Treaty Collection / właściwy depozytariusz"),
        localRecord("un_credentials_dossier", "Dokumenty źródłowe właściwego wystawcy"),
        localRecord("who_constitution_record", "WHO — Konstytucja"),
        localRecord("who_ihr_status_record", "WHO — właściwa wersja IHR"),
        localRecord("who_fctc_status_record", "WHO FCTC / właściwy depozytariusz"),
        localRecord("who_pandemic_agreement_status", "WHO — oficjalne dokumenty porozumienia"),
        localRecord("who_classification_record", "WHO — klasyfikacje"),
        localRecord("who_guideline_record", "WHO — wytyczne"),
        localRecord("un_human_rights_report", "Autor raportu własnego"),
        localRecord("who_public_health_report", "Autor raportu własnego"),
        preparation("un_ecosoc_consultative_status_application", "ECOSOC — właściwa procedura NGO"),
        preparation("un_dgc_association_application", "DGC — właściwa procedura organizacji"),
        preparation("un_event_adhoc_accreditation_request", "Organizator konkretnego wydarzenia ONZ"),
        preparation("un_ecosoc_written_statement", "ECOSOC — właściwa sesja i procedura"),
        preparation("un_ecosoc_oral_statement_request", "ECOSOC — właściwa sesja i procedura"),
        preparation("ohchr_special_procedures_submission", "OHCHR — procedury specjalne"),
        preparation("who_civil_society_engagement_request", "WHO — właściwy mechanizm współpracy"),
        preparation("un_individual_civil_society_submission", "Właściwy adresat w systemie ONZ"),
        preparation("un_international_memorandum", "Właściwy organ systemu ONZ"),
        preparation("un_human_rights_submission", "Właściwy mechanizm praw człowieka ONZ"),
        spec("icvp", InternationalIssuerKind.HEALTH_PROFESSIONAL, "Uprawniony punkt szczepień / właściwy organ zdrowia", InternationalDocumentMode.PROFESSIONAL_CERTIFICATE, true, true),
        spec("medical_summary", InternationalIssuerKind.DOCUMENT_HOLDER, "Pacjent lub placówka medyczna — zależnie od autora", InternationalDocumentMode.PERSONAL_INFORMATION),
        spec("allergy_card", InternationalIssuerKind.DOCUMENT_HOLDER, "Pacjent; rozpoznanie może potwierdzić lekarz", InternationalDocumentMode.PERSONAL_INFORMATION),
        spec("medication_card", InternationalIssuerKind.DOCUMENT_HOLDER, "Pacjent; zestawienie może zweryfikować lekarz lub farmaceuta", InternationalDocumentMode.PERSONAL_INFORMATION),
        spec("fit_to_travel", InternationalIssuerKind.HEALTH_PROFESSIONAL, "Lekarz uprawniony według prawa właściwego", InternationalDocumentMode.PROFESSIONAL_CERTIFICATE, true, false),
        spec("fit_to_fly", InternationalIssuerKind.HEALTH_PROFESSIONAL, "Lekarz uprawniony; przewoźnik może wymagać własnego formularza", InternationalDocumentMode.PROFESSIONAL_CERTIFICATE, true, false),
        spec("rehabilitation_report", InternationalIssuerKind.HEALTH_PROFESSIONAL, "Fizjoterapeuta lub lekarz w granicach kompetencji", InternationalDocumentMode.PROFESSIONAL_CERTIFICATE, true, false),
        spec("functional_report", InternationalIssuerKind.HEALTH_PROFESSIONAL, "Właściwy specjalista w granicach kompetencji", InternationalDocumentMode.PROFESSIONAL_CERTIFICATE, true, false),
        spec("disability_opinion", InternationalIssuerKind.HEALTH_PROFESSIONAL, "Lekarz lub terapeuta; formalne orzeczenie wydaje właściwy organ", InternationalDocumentMode.PROFESSIONAL_CERTIFICATE, true, false),
        spec("eu_parking_card", InternationalIssuerKind.TRANSPORT_AUTHORITY, "Właściwy organ państwa wydającego", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("prc", InternationalIssuerKind.HEALTH_INSURANCE_INSTITUTION, "Właściwa instytucja ubezpieczenia zdrowotnego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("s1", InternationalIssuerKind.HEALTH_INSURANCE_INSTITUTION, "Właściwa instytucja ubezpieczenia zdrowotnego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("s2", InternationalIssuerKind.HEALTH_INSURANCE_INSTITUTION, "Właściwa instytucja ubezpieczenia zdrowotnego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("s3", InternationalIssuerKind.HEALTH_INSURANCE_INSTITUTION, "Właściwa instytucja ubezpieczenia zdrowotnego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("da1", InternationalIssuerKind.SOCIAL_SECURITY_INSTITUTION, "Właściwa instytucja zabezpieczenia społecznego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("cross_border_prescription", InternationalIssuerKind.HEALTH_PROFESSIONAL, "Osoba uprawniona według prawa państwa wystawienia", InternationalDocumentMode.PROFESSIONAL_CERTIFICATE, true, false),
        spec("refund_claim", InternationalIssuerKind.HEALTH_INSURANCE_INSTITUTION, "Właściwa instytucja ubezpieczenia zdrowotnego", InternationalDocumentMode.AUTHORITY_APPLICATION, false, false),
        spec("a1", InternationalIssuerKind.SOCIAL_SECURITY_INSTITUTION, "Właściwa instytucja zabezpieczenia społecznego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("u1", InternationalIssuerKind.SOCIAL_SECURITY_INSTITUTION, "Właściwa instytucja zabezpieczenia społecznego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("u2", InternationalIssuerKind.SOCIAL_SECURITY_INSTITUTION, "Właściwa instytucja zabezpieczenia społecznego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("epc", InternationalIssuerKind.PROFESSIONAL_AUTHORITY, "Właściwy organ państwa członkowskiego", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("good_standing", InternationalIssuerKind.PROFESSIONAL_AUTHORITY, "Właściwy samorząd lub organ zawodowy", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("professional_status", InternationalIssuerKind.PROFESSIONAL_AUTHORITY, "Właściwy organ rejestrowy lub samorząd zawodowy", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("qualification_recognition", InternationalIssuerKind.PROFESSIONAL_AUTHORITY, "Organ właściwy do uznania kwalifikacji", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("diploma", InternationalIssuerKind.EDUCATION_INSTITUTION, "Uczelnia lub instytucja nadająca kwalifikację", InternationalDocumentMode.EDUCATION_RECORD, true, true),
        spec("education_certificate", InternationalIssuerKind.EDUCATION_INSTITUTION, "Szkoła lub instytucja edukacyjna", InternationalDocumentMode.EDUCATION_RECORD, true, true),
        spec("diploma_supplement", InternationalIssuerKind.EDUCATION_INSTITUTION, "Uczelnia wydająca dyplom", InternationalDocumentMode.EDUCATION_RECORD, true, true),
        spec("birth_certificate", InternationalIssuerKind.CIVIL_REGISTRY, "Właściwy zagraniczny urząd stanu cywilnego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("marriage_certificate", InternationalIssuerKind.CIVIL_REGISTRY, "Właściwy zagraniczny urząd stanu cywilnego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("death_certificate", InternationalIssuerKind.CIVIL_REGISTRY, "Właściwy zagraniczny urząd stanu cywilnego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("marital_status", InternationalIssuerKind.CIVIL_REGISTRY, "Właściwy organ stanu cywilnego", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("capacity_to_marry", InternationalIssuerKind.CIVIL_REGISTRY, "Właściwy organ państwa wydającego", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("residence_certificate", InternationalIssuerKind.CIVIL_REGISTRY, "Właściwy organ administracji lokalnej", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("citizenship_certificate", InternationalIssuerKind.CIVIL_REGISTRY, "Właściwy organ ds. obywatelstwa", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("life_certificate", InternationalIssuerKind.CIVIL_REGISTRY, "Organ lub osoba uprawniona w danej procedurze", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("criminal_record_foreign", InternationalIssuerKind.COURT_OR_AUTHORITY, "Właściwy organ rejestru karnego państwa wydającego", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("divorce_decree", InternationalIssuerKind.COURT_OR_AUTHORITY, "Właściwy sąd lub organ państwa wydającego", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("adoption_certificate", InternationalIssuerKind.COURT_OR_AUTHORITY, "Właściwy sąd lub organ adopcyjny", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("parentage_certificate", InternationalIssuerKind.CIVIL_REGISTRY, "Właściwy organ stanu cywilnego lub sąd", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("international_driving_permit", InternationalIssuerKind.TRANSPORT_AUTHORITY, "Organ lub upoważniona organizacja państwa wydającego", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("travel_document", InternationalIssuerKind.IMMIGRATION_AUTHORITY, "Właściwy organ państwa wydającego", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("residence_card", InternationalIssuerKind.IMMIGRATION_AUTHORITY, "Właściwy organ ds. cudzoziemców", InternationalDocumentMode.AUTHORITY_APPLICATION, false, true),
        spec("passport_record", InternationalIssuerKind.DOCUMENT_HOLDER, "Organ wydający wskazany na oryginalnym dokumencie", InternationalDocumentMode.HOLDER_MAINTAINED_RECORD),

        spec("vatican_passport_ordinary", InternationalIssuerKind.VATICAN_CITY_STATE_AUTHORITY, "Governorate Państwa Watykańskiego — właściwy urząd paszportowy", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("holy_see_passport_diplomatic", InternationalIssuerKind.HOLY_SEE_AUTHORITY, "Sekretariat Stanu Stolicy Apostolskiej — właściwa służba", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("holy_see_passport_service", InternationalIssuerKind.HOLY_SEE_AUTHORITY, "Sekretariat Stanu Stolicy Apostolskiej — właściwa służba", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("holy_see_passport_temporary_service", InternationalIssuerKind.HOLY_SEE_AUTHORITY, "Sekretariat Stanu Stolicy Apostolskiej — właściwa służba", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("vatican_citizenship_certificate", InternationalIssuerKind.VATICAN_CITY_STATE_AUTHORITY, "Governorate Państwa Watykańskiego — właściwa służba obywatelstwa", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("ecclesiastical_baptism_certificate", InternationalIssuerKind.ECCLESIASTICAL_AUTHORITY, "Parafia lub diecezja prowadząca księgę chrztów", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("ecclesiastical_marriage_certificate", InternationalIssuerKind.ECCLESIASTICAL_AUTHORITY, "Parafia lub diecezja prowadząca księgę małżeństw", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("ecclesiastical_death_certificate", InternationalIssuerKind.ECCLESIASTICAL_AUTHORITY, "Parafia lub diecezja prowadząca właściwą księgę", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("canonical_status_certificate", InternationalIssuerKind.ECCLESIASTICAL_AUTHORITY, "Właściwa kuria / ordynariusz / przełożony kompetentny według prawa kanonicznego", InternationalDocumentMode.PROFESSIONAL_CERTIFICATE, true, false),
        spec("clerical_ordination_certificate", InternationalIssuerKind.ECCLESIASTICAL_AUTHORITY, "Diecezja lub instytut życia konsekrowanego właściwy dla święceń", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec("apostolic_nunciature_credential", InternationalIssuerKind.APOSTOLIC_NUNCIATURE, "Właściwa nuncjatura apostolska lub Sekretariat Stanu", InternationalDocumentMode.AUTHORITY_ISSUED_RECORD),
        spec(INTERNATIONAL_DONATION_WORSHIP_ID, InternationalIssuerKind.DOCUMENT_HOLDER, "Darczyńca i uprawniony przedstawiciel podmiotu religijnego", InternationalDocumentMode.HOLDER_MAINTAINED_RECORD, true, false),
        spec(INTERNATIONAL_DONATION_NGO_ID, InternationalIssuerKind.DOCUMENT_HOLDER, "Darczyńca i uprawniony przedstawiciel organizacji pozarządowej", InternationalDocumentMode.HOLDER_MAINTAINED_RECORD, true, false),
        spec(INTERNATIONAL_DONATION_PERSON_ID, InternationalIssuerKind.DOCUMENT_HOLDER, "Darczyńca i obdarowany", InternationalDocumentMode.HOLDER_MAINTAINED_RECORD, true, false)
    ).associateBy { it.documentId }

    fun find(documentId: String): InternationalDocumentWorkflow? = all[documentId]
}

/** Local source cards and records are not copies of institutional originals. */
internal object UnLocalDocumentProvenance {
    val referenceIds = setOf(
        "un_charter_record", "un_official_document_record", "un_general_assembly_resolution",
        "un_security_council_resolution", "un_treaty_status_record", "un_credentials_dossier",
        "who_constitution_record", "who_ihr_status_record", "who_fctc_status_record",
        "who_pandemic_agreement_status", "who_classification_record", "who_guideline_record"
    )
    val authorReportIds = setOf("un_human_rights_report", "who_public_health_report")
}
internal enum class UnLocalDocumentKind(val prefix: String) {
    PREPARATION("Pismo własne — "),
    REFERENCE("Karta ewidencyjna — "),
    REPORT("Raport własny — ")
}
internal fun unLocalDocumentKind(documentId: String): UnLocalDocumentKind? = when (documentId) {
    in InternationalDocumentWorkflowCatalog.unPreparatoryIds -> UnLocalDocumentKind.PREPARATION
    in UnLocalDocumentProvenance.referenceIds -> UnLocalDocumentKind.REFERENCE
    in UnLocalDocumentProvenance.authorReportIds -> UnLocalDocumentKind.REPORT
    else -> null
}
internal fun pdfDocumentDisplayTitle(documentId: String, title: String): String {
    val kind = unLocalDocumentKind(documentId)
    if (kind != null) {
        // Keep the correct category on repeated exports; do not strip source text.
        return if (title.startsWith(kind.prefix)) title else kind.prefix + title
    }
    return if (InternationalDocumentWorkflowCatalog.find(documentId)?.authorityIssuesOriginal == true)
        "Dane / wniosek dotyczący: $title" else title
}

/**
 * Evidence record for an institution's graphic asset. This is a provenance
 * gate, not a legal determination: approval must be checked against the
 * institution's actual permission or the official template's terms.
 */
internal data class InstitutionalAssetAuthorization(
    val owner: String,
    val sourceUrl: String,
    val rightsBasis: String,
    val authorizationReference: String,
    val verifiedBy: String,
    val version: String,
    val effectiveFrom: LocalDate,
    val effectiveUntil: LocalDate? = null,
    /** Exact asset types explicitly covered by the permission / official publication terms. */
    val permittedKinds: Set<String> = emptySet()
) {
    fun isCompleteFor(date: LocalDate = LocalDate.now()): Boolean =
        owner.isNotBlank() &&
            sourceUrl.startsWith("https://", ignoreCase = true) &&
            rightsBasis.isNotBlank() &&
            authorizationReference.isNotBlank() &&
            verifiedBy.isNotBlank() &&
            version.isNotBlank() &&
            !date.isBefore(effectiveFrom) &&
            (effectiveUntil == null || !date.isAfter(effectiveUntil))
}

internal object InstitutionalAssetPolicy {
    private val neverRenderAsImage = setOf("Wzór podpisu odręcznego", "Grafika hologramu / zabezpieczenia")

    fun mayRender(kind: String, authorization: InstitutionalAssetAuthorization?): Boolean {
        if (kind in neverRenderAsImage) return false
        return authorization?.let { it.isCompleteFor() && kind in it.permittedKinds } == true
    }
}

/**
 * A source-controlled template record. No official template is usable until
 * the exact jurisdictional source and permission/effective-date metadata exist.
 */
internal data class InstitutionalTemplateApproval(
    val documentId: String,
    val jurisdiction: String,
    val issuingAuthority: String,
    val sourceUrl: String,
    val sourceTitle: String,
    val sourceVersion: String,
    val rightsBasis: String,
    val approvalReference: String,
    val checkedBy: String,
    val effectiveFrom: LocalDate,
    val effectiveUntil: LocalDate? = null
) {
    fun isUsableFor(date: LocalDate = LocalDate.now()): Boolean =
        documentId in InternationalDocumentWorkflowCatalog.all &&
            unLocalDocumentKind(documentId) == null &&
            jurisdiction.isNotBlank() &&
            issuingAuthority.isNotBlank() &&
            sourceUrl.startsWith("https://", ignoreCase = true) &&
            sourceTitle.isNotBlank() &&
            sourceVersion.isNotBlank() &&
            rightsBasis.isNotBlank() &&
            approvalReference.isNotBlank() &&
            checkedBy.isNotBlank() &&
            !date.isBefore(effectiveFrom) &&
            (effectiveUntil == null || !date.isAfter(effectiveUntil))
}

internal object InstitutionalTemplateCatalog {
    /**
     * Empty by default: adding an entry requires a verified official source
     * and documented permission or an applicable public-use basis.
     */
    val approved: Map<String, InstitutionalTemplateApproval> = emptyMap()

    fun findUsable(documentId: String, date: LocalDate = LocalDate.now()): InstitutionalTemplateApproval? =
        approved[documentId]?.takeIf { it.isUsableFor(date) }
}
