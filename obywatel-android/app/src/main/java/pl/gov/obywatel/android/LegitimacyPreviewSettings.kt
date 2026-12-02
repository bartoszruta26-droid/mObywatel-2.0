// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.app.ActivityManager
import android.os.Build
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Movie
import android.graphics.RectF
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow
import kotlin.math.roundToInt

// Visual parity: checkmark scan frame and horizontal gradient identity-card shortcut.
internal data class CredentialFieldOption(val key: String, val label: String)

internal fun credentialFieldOptions(documentKey: String): List<Pair<String, String>> {
    val subdocumentFields = churchGraphicDocumentFields(documentKey)
        .ifEmpty { familyEntityGraphicDocumentFields(documentKey) }
        .ifEmpty { officialGraphicDocumentFields(documentKey) }
    // Pola katalogowe są zapisywane w magazynie pod prefiksem doc_<id>_.
    // Używamy tych samych kluczy w edytorze, ustawieniach widoczności i podglądzie karty.
    val schemaFields = if (documentKey == GLOBAL_LEGITIMACY_APPEARANCE_KEY ||
        documentKey in setOf("bank_accounts", "rod_bank_accounts", "entity_bank_accounts")) emptyList() else
        documentEditorFieldDefinitions(documentKey).map { definition ->
            "doc_${documentKey}_${definition.key}" to definition.label
        }
    // Formularze podrzędne zachowują własne pola field_N. Nie wykluczamy
    // jednak dodatkowych, jawnie zdefiniowanych pól schematu dokumentu (doc_<id>_),
    // ponieważ niektóre dokumenty łączą oba zestawy, np. formularze orzeczeń Fundacji.
    if (subdocumentFields.isNotEmpty() || schemaFields.isNotEmpty()) {
        return (subdocumentFields + schemaFields).distinctBy { it.first }
    }

    return (when (documentKey) {
    "parliament" -> listOf(
        "mpCardNumber" to "Numer ewidencyjny legitymacji", "mpTerm" to "Kadencja",
        "mpDistrict" to "Okręg wyborczy", "mpStart" to "Data rozpoczęcia mandatu",
        "mpEnd" to "Data zakończenia mandatu", "mpCardIssueDate" to "Data wydania legitymacji",
        "mpIssuer" to "Organ / osoba wystawiająca", "mpStatus" to "Status legitymacji",
        "mpMandateSource" to "Źródło potwierdzenia mandatu", "mpOathDate" to "Data złożenia ślubowania",
        "mpOathPlace" to "Miejsce / okoliczności wypowiedzenia ślubowania",
        "mpOathEvidence" to "Źródło potwierdzenia (np. protokół, nagranie, publikacja)"
    )
    "training" -> listOf(
        "trainingInstitution" to "Nazwa instytucji szkoleniowej",
        "trainingInstitutionAddress" to "Adres instytucji",
        "trainingInstitutionRegistry" to "Numer wpisu / rejestru instytucji (jeśli dotyczy)",
        "trainingCardNumber" to "Numer legitymacji uczestnika",
        "trainingCourseName" to "Nazwa kursu / kierunek kształcenia",
        "trainingCourseCode" to "Symbol lub numer kursu",
        "trainingStartDate" to "Data rozpoczęcia kursu",
        "trainingEndDate" to "Planowana data zakończenia kursu",
        "trainingIssueDate" to "Data wydania legitymacji",
        "trainingValidUntil" to "Ważna do",
        "trainingStatus" to "Status uczestnictwa",
        "trainingIssuer" to "Osoba upoważniona do wystawienia",
        "trainingSignature" to "Imię i nazwisko / podpis wystawcy",
        "trainingCompletionDate" to "Rzeczywista data ukończenia kursu",
        "trainingHours" to "Liczba godzin kształcenia",
        "trainingAssessment" to "Zaliczenie / egzamin / wynik",
        "trainingCertificateNumber" to "Numer zaświadczenia o ukończeniu",
        "trainingForm" to "Forma kształcenia"
    )
    "professional" -> listOf(
        "professionalTitle" to "Nazwa zawodu / roli",
        "professionalNumber" to "Numer dokumentu / kwalifikacji",
        "professionalNumberType" to "Rodzaj numeru dokumentu",
        "professionalIssuer" to "Organ / wystawca",
        "professionalIssueDate" to "Data wydania",
        "professionalValidity" to "Ważny do / bezterminowo",
        "professionalSpeciality" to "Nazwa rejestru",
        "professionalRegisterUrl" to "Adres rejestru / wpisu",
        "professionalQualification" to "Zakres uprawnień / czynności",
        "professionalLegalBasis" to "Podstawa prawna / regulaminowa",
        "professionalStatus" to "Status (np. aktywny, wygasły, do weryfikacji)"
    )
    "professional_medical", "professional_education", "professional_therapeutic", "professional_other" -> listOf(
        "firstNames" to "Imiona", "lastName" to "Nazwisko", "professionalTitle" to "Tytuł / kwalifikacja",
        "professionalNumber" to "Numer dokumentu", "professionalIssuer" to "Wystawca",
        "professionalValidity" to "Termin ważności", "professionalSpeciality" to "Specjalność",
        "professionalQualification" to "Zakres kwalifikacji"
    )
    "student" -> listOf(
        "studentUniversity" to "Nazwa uczelni",
        "studentUniversityAddress" to "Adres uczelni",
        "studentUniversityId" to "Identyfikator uczelni / jednostki",
        "studentCardNumber" to "Numer legitymacji / numer albumu",
        "studentNames" to "Imię i nazwisko studenta zapisane w dokumencie",
        "studentFaculty" to "Wydział / jednostka organizacyjna",
        "studentProgramme" to "Kierunek studiów",
        "studentLevel" to "Poziom studiów",
        "studentProfile" to "Profil / forma studiów",
        "studentYear" to "Rok i semestr studiów",
        "studentAcademicYear" to "Rok akademicki",
        "studentIssueDate" to "Data wydania dokumentu",
        "studentValidity" to "Termin ważności / aktualizacji",
        "studentStatus" to "Status studenta",
        "studentIssuer" to "Osoba / jednostka wydająca"
    )
    "bank_accounts", "rod_bank_accounts", "entity_bank_accounts" -> buildList {
        val labels = listOf(
            "Nazwa własna rachunku", "Bank / instytucja prowadząca",
            "Waluta (np. PLN, EUR, USD, CHF)", "Numer rachunku / IBAN", "Kod BIC / SWIFT",
            "Posiadacz / współposiadacze", "Rodzaj rachunku", "Kraj prowadzenia rachunku",
            "Status rachunku", "Data otwarcia", "Data zamknięcia", "Cel / przeznaczenie", "Uwagi"
        )
        repeat(30) { accountIndex ->
            labels.forEachIndexed { fieldIndex, label ->
                add("account_${accountIndex}_${fieldIndex}" to label)
            }
        }
    }
    "identity" -> listOf(
        "firstNames" to "Imię / imiona", "lastName" to "Nazwisko",
        "birthDate" to "Data urodzenia", "birthPlace" to "Miejsce urodzenia",
        "citizenship" to "Obywatelstwo", "sex" to "Płeć (dane deklarowane)",
        "birthSurname" to "Nazwisko rodowe", "pesel" to "Numer PESEL",
        "idNumber" to "Numer dokumentu tożsamości", "idIssueDate" to "Data wydania",
        "idExpiryDate" to "Data ważności", "idIssuer" to "Organ wydający",
        "idStatus" to "Status dokumentu",
        "idPreviousNumber" to "Numer poprzedniego dokumentu (jeśli dotyczy)",
        "idLossOrInvalidationDate" to "Data utraty / unieważnienia"
    )
    "passport" -> listOf(
        "passportNumber" to "Numer dokumentu paszportowego",
        "passportCountry" to "Państwo wydania",
        "passportIssueDate" to "Data wydania",
        "passportExpiryDate" to "Data ważności",
        "passportIssuer" to "Organ wydający",
        "passportType" to "Rodzaj dokumentu podróży",
        "passportHolderNames" to "Imiona i nazwisko zapisane w paszporcie",
        "passportBirthPlace" to "Miejsce urodzenia",
        "passportCitizenship" to "Obywatelstwo w dokumencie",
        "passportSex" to "Płeć w dokumencie",
        "passportStatus" to "Status dokumentu",
        "passportLossDate" to "Data utraty / unieważnienia"
    )
    "family", "organization_family" -> listOf(
        "familyDocNumber" to "Numer rodowego dokumentu",
        "familyName" to "Nazwa rodu",
        "familyLine" to "Linia / gałąź rodu",
        "familyRole" to "Miejsce w strukturze rodu",
        "familyRegistry" to "Osoba lub organ prowadzący ewidencję",
        "familyIssueDate" to "Data sporządzenia",
        "familyExpiryDate" to "Data przeglądu / aktualizacji wpisu",
        "familySource" to "Podstawa wpisu / dokument źródłowy",
        "familyRegistryPlace" to "Miejsce prowadzenia ewidencji",
        "familyResidence" to "Miejsce zamieszkania (wpis dobrowolny)",
        "familyFatherLine" to "Linia rodowa ojca",
        "familyMotherLine" to "Linia rodowa matki",
        "familyNotes" to "Uwagi ewidencyjne",
        "familyHolderSignature" to "Imię i nazwisko posiadacza / podpis",
        "familyRegistrarSignature" to "Imię i nazwisko wystawcy / podpis"
    )
    "disability" -> listOf(
        "disabilityAuthorityName" to "Nazwa organu / podmiotu / wystawcy",
        "disabilityIssuerName" to "Imię, nazwisko lub nazwa wystawcy",
        "disabilityCounty" to "Powiat / miasto na prawach powiatu",
        "disabilityLegalBasis" to "Podstawa prawna / cel wydania",
        "disabilityLegalProvision" to "Przepis określający skutki lub równoważność",
        "disabilityEquivalentEffect" to "Zakres uznania / równoważności",
        "disabilityFoundationName" to "Fundacja / podmiot prowadzący",
        "disabilityFoundationStatute" to "Podstawa statutowa / uchwała fundacji",
        "disabilityFoundationLegalBasis" to "Podstawa prawna i regulacyjna wskazana przez wystawcę",
        "disabilityMedicalQualification" to "Zawód / kwalifikacje osoby wystawiającej",
        "disabilitySelfDeclarationDate" to "Data złożenia oświadczenia",
        "disabilitySelfDeclarationBasis" to "Podstawa i cel oświadczenia",
        "disabilityDecisionNumber" to "Numer orzeczenia / rozstrzygnięcia",
        "disabilityDecisionDate" to "Data wydania",
        "disabilityDecisionPlace" to "Miejsce wydania",
        "disabilityPersonName" to "Osoba, której dotyczy orzeczenie",
        "disabilityBirthDate" to "Data urodzenia",
        "disabilityPeselOrId" to "PESEL / identyfikator ewidencyjny",
        "disabilityCategory" to "Kategoria",
        "disabilityDegree" to "Stopień niepełnosprawności",
        "disabilityCauseCodes" to "Symbole przyczyn (maks. 3 w orzeczeniu powiatowym)",
        "disabilityValidity" to "Okres, na jaki ustalono status",
        "disabilityFromDate" to "Data, od której ustalono niepełnosprawność",
        "disabilityEmployment" to "Wskazania dotyczące zatrudnienia",
        "disabilityTraining" to "Wskazania dotyczące szkolenia",
        "disabilityTherapy" to "Terapia zajęciowa / rehabilitacja",
        "disabilityAssistiveDevices" to "Przedmioty ortopedyczne / środki pomocnicze",
        "disabilityCare" to "Opieka / pomoc innej osoby",
        "disabilityMobility" to "Środowiskowy system wsparcia",
        "disabilityParking" to "Wskazania dotyczące karty parkingowej",
        "disabilityAssessmentMethod" to "Metoda oceny (np. ICF)",
        "disabilityWhodasScore" to "WHODAS 2.0 — wynik / data oceny",
        "disabilityMedicalAssessment" to "Lekarz / osoba dokonująca oceny",
        "disabilityPanelMembers" to "Skład zespołu / osoby uczestniczące w ocenie",
        "disabilityChairperson" to "Przewodniczący zespołu",
        "disabilitySignature" to "Osoba podpisująca / zatwierdzająca",
        "disabilityAppealInfo" to "Tryb odwołania / weryfikacji",
        "disabilityApplicationDate" to "Data złożenia wniosku",
        "disabilityCaseNumber" to "Numer sprawy",
        "disabilityDeliveryDate" to "Data doręczenia rozstrzygnięcia",
        "disabilityDecisionType" to "Rodzaj rozstrzygnięcia",
        "disabilityAppealOutcome" to "Wynik odwołania / sprzeciwu",
        "disabilityDuplicateInfo" to "Duplikat / zmiana dokumentu",
        "disabilitySourceAttachment" to "Nazwa / opis dokumentu źródłowego"
    )
    "church", "church_bishop", "church_archbishop", "church_cardinal", "church_abbot", "church_minister", "church_missionary" -> listOf(
        "firstNames" to "Imiona", "lastName" to "Nazwisko", "churchRole" to "Posługa / godność",
        "churchDocumentNumber" to "Numer dokumentu", "churchIssueDate" to "Data wydania",
        "churchValidity" to "Okres obowiązywania", "churchIssuer" to "Wystawca"
    )
    "organization_foundation", "organization_association", "organization_church", "organization_company", "entity", "business", "registry" -> listOf(
        "entityName" to "Nazwa podmiotu", "entityKrs" to "Numer KRS", "entityNip" to "NIP",
        "entityRegon" to "REGON", "entityRepresentative" to "Reprezentant"
    )
    "loyalty_cards" -> buildList {
        repeat(25) { index ->
            val number = index + 1
            val prefix = "loyalty$number"
            add("${prefix}Store" to "Sklep / marka")
            add("${prefix}Program" to "Nazwa programu lojalnościowego")
            add("${prefix}Number" to "Numer karty nadany przez sklep")
            add("${prefix}LocalId" to "Lokalny numer ewidencyjny")
            add("${prefix}Barcode" to "Treść kodu kreskowego")
            add("${prefix}Qr" to "Treść kodu QR")
            add("${prefix}Status" to "Status karty")
        }
        add("loyaltyExtraSource" to "Źródło danych / dokument źródłowy")
        add("loyaltyExtraLegalBasis" to "Podstawa prawna / regulaminowa")
        add("loyaltyExtraVerifiedAt" to "Data ostatniej weryfikacji danych")
        add("loyaltyExtraVerifiedBy" to "Podmiot / osoba potwierdzająca dane")
        add("loyaltyExtraNotes" to "Adnotacje i informacje uzupełniające")
    }
    "loyalty" -> listOf(
        "loyaltyName" to "Nazwa programu", "loyaltyNumber" to "Numer karty", "loyaltyHolder" to "Posiadacz"
    )
    "children" -> listOf(
        "firstNames" to "Imiona", "lastName" to "Nazwisko", "birthDate" to "Data urodzenia",
        "childRelationship" to "Relacja", "guardianName" to "Opiekun", "childDocumentNumber" to "Numer dokumentu"
    )
    "vaccines" -> listOf(
        "firstNames" to "Imiona", "lastName" to "Nazwisko", "vaccineName" to "Preparat",
        "vaccineDate" to "Data szczepienia", "vaccineDose" to "Dawka", "vaccineBatch" to "Seria",
        "vaccineIssuer" to "Podmiot wykonujący"
    )
    "civil" -> listOf(
        "firstNames" to "Imiona", "lastName" to "Nazwisko", "civilDocumentNumber" to "Numer dokumentu",
        "civilIssueDate" to "Data sporządzenia", "civilIssuer" to "Wystawca"
    )
    "profile" -> listOf(
        "firstNames" to "Imię / imiona", "lastName" to "Nazwisko",
        "contactPhone" to "Telefon kontaktowy",
        "contactEmail" to "Adres poczty elektronicznej",
        "contactOrganization" to "Organizacja",
        "contactTitle" to "Stanowisko",
        "contactUrl" to "Strona internetowa",
        "contactAddress" to "Adres kontaktowy",
        "fatherNames" to "Imiona ojca",
        "fatherSurname" to "Nazwisko ojca",
        "motherNames" to "Imiona matki",
        "motherSurname" to "Nazwisko rodowe matki"
    )
    "birth_extract" -> listOf("civilActType" to "Rodzaj aktu", "firstNames" to "Imiona", "lastName" to "Nazwisko", "birthDate" to "Data urodzenia", "civilDocumentNumber" to "Numer aktu", "civilExtractType" to "Rodzaj odpisu", "civilIssueDate" to "Data wydania", "civilIssuer" to "Wystawca")
    "marriage_extract" -> listOf("civilActType" to "Rodzaj aktu", "spouseNames" to "Małżonkowie", "marriageDate" to "Data zawarcia małżeństwa", "civilDocumentNumber" to "Numer aktu", "civilExtractType" to "Rodzaj odpisu", "civilIssueDate" to "Data wydania", "civilIssuer" to "Wystawca")
    "death_extract" -> listOf("deceasedName" to "Osoba zmarła", "deathDate" to "Data zgonu", "civilDocumentNumber" to "Numer aktu", "civilIssueDate" to "Data wydania", "civilIssuer" to "Wystawca")
    "large_family" -> listOf("firstNames" to "Imię i nazwisko", "pesel" to "PESEL / data urodzenia", "largeFamilyNumber" to "Numer karty", "largeFamilyType" to "Typ karty", "largeFamilyIssueDate" to "Data wydania", "largeFamilyExpiry" to "Ważna do", "issuer" to "Organ wydający", "status" to "Status")
    "blood_donor" -> listOf("firstNames" to "Imię i nazwisko", "bloodDonorNumber" to "Numer legitymacji", "bloodDonorTitle" to "Stopień / tytuł", "bloodDonorLitres" to "Liczba oddanych litrów", "bloodDonorIssueDate" to "Data przyznania", "issuer" to "Organ wydający", "status" to "Status")
    "disability_card" -> listOf("firstNames" to "Imię i nazwisko", "disabilityCardNumber" to "Numer legitymacji", "disabilityCardIssueDate" to "Data wydania", "disabilityCardExpiry" to "Data ważności", "issuer" to "Organ wydający", "disabilityDecisionNumber" to "Numer orzeczenia", "disabilityDegree" to "Stopień", "status" to "Status")
    "vehicle_registration" -> listOf("vehicleRegistrationNumber" to "Numer rejestracyjny", "vehicleVin" to "VIN", "vehicleMakeModel" to "Marka i model", "vehicleDocumentNumber" to "Numer dowodu", "vehicleOwner" to "Właściciel", "vehicleFirstRegistration" to "Data pierwszej rejestracji", "issuer" to "Organ rejestrujący", "vehicleInspectionDue" to "Termin badania technicznego", "status" to "Status")
    "insurance_vehicle", "insurance_professional", "insurance_private", "insurance_business" -> listOf("insuranceProvider" to "Ubezpieczyciel", "insurancePolicyNumber" to "Numer polisy", "insuranceInsured" to "Ubezpieczony", "insuranceScope" to "Zakres ochrony", "insuranceStart" to "Okres ochrony od", "insuranceEnd" to "Okres ochrony do", "insuranceCoverageAmount" to "Suma gwarancyjna", "insuranceExclusions" to "Wyłączenia / uwagi", "insurancePremiumPaidDate" to "Data opłacenia składki", "entityName" to "Nazwa firmy / podmiotu", "entityNip" to "NIP", "insuranceStatus" to "Status")
    "criminal_record" -> listOf("firstNames" to "Imię i nazwisko", "pesel" to "PESEL", "criminalRecordNumber" to "Numer zaświadczenia", "criminalRecordIssueDate" to "Data wydania", "issuer" to "Organ wydający", "criminalRecordScope" to "Zakres informacji", "status" to "Status weryfikacji pliku")
    "mission_travel" -> listOf("missionOrganization" to "Organizacja", "missionBasis" to "Podstawa delegowania", "missionHolder" to "Delegowany", "missionRole" to "Funkcja / rola", "missionScope" to "Cel i zakres misji", "missionDestination" to "Państwo docelowe", "missionStart" to "Data rozpoczęcia", "missionEnd" to "Data zakończenia", "missionNumber" to "Numer decyzji", "missionInsurance" to "Ubezpieczenie i kontakt", "missionPermits" to "Wizy / zgody / akredytacje", "status" to "Status dokumentów")
    "ehic" -> listOf("firstNames" to "Imię i nazwisko", "ehicNumber" to "Numer karty", "pesel" to "Numer identyfikacyjny", "issuer" to "Instytucja wydająca", "ehicIssueDate" to "Data wydania", "ehicExpiry" to "Data ważności", "status" to "Status")
    "eu_education" -> listOf("firstNames" to "Imię i nazwisko", "professionalTitle" to "Kwalifikacja / zawód", "educationInstitution" to "Instytucja kształcąca", "educationLevel" to "Poziom kształcenia", "educationDiplomaNumber" to "Numer dyplomu", "issuer" to "Organ wydający", "educationLegalBasis" to "Podstawa prawna", "educationDestination" to "Państwo docelowe", "educationIssueDate" to "Data wydania", "educationCaseNumber" to "Numer sprawy", "educationScope" to "Zakres potwierdzenia", "status" to "Status")
    "signed_pdf", "imported" -> listOf(
        "documentTitle" to "Nazwa dokumentu", "documentNumber" to "Numer dokumentu",
        "documentIssuer" to "Wystawca", "documentDate" to "Data dokumentu"
    )
    else -> listOf(
        "firstNames" to "Imiona", "lastName" to "Nazwisko", "documentNumber" to "Numer dokumentu",
        "issueDate" to "Data wydania", "expiryDate" to "Termin ważności", "issuer" to "Wystawca"
    )
} + schemaFields).distinctBy { it.first }
}

internal fun credentialVisibleFields(
    fields: List<Triple<String, String, String>>,
    visibleFieldsConfigured: Boolean,
    visibleFieldKeys: Set<String>
): List<Triple<String, String, String>> =
    if (!visibleFieldsConfigured) fields else fields.filter { it.first in visibleFieldKeys }

internal const val CREDENTIAL_FIELD_HIDDEN = "NONE"
internal const val CREDENTIAL_FIELD_FRONT = "FRONT"
internal const val CREDENTIAL_FIELD_BACK = "BACK"

internal fun credentialFieldSide(
    key: String,
    visibleFieldsConfigured: Boolean,
    visibleFieldKeys: Set<String>,
    fieldSides: Map<String, String>
): String = fieldSides[key]?.takeIf { it in setOf(CREDENTIAL_FIELD_HIDDEN, CREDENTIAL_FIELD_FRONT, CREDENTIAL_FIELD_BACK) }
    ?: if (!visibleFieldsConfigured || key in visibleFieldKeys) CREDENTIAL_FIELD_FRONT else CREDENTIAL_FIELD_HIDDEN

internal fun splitCredentialFieldsForSides(
    fields: List<Triple<String, String, String>>,
    orientation: String,
    visibleFieldsConfigured: Boolean = false,
    visibleFieldKeys: Set<String> = emptySet(),
    fieldSides: Map<String, String> = emptyMap()
): Pair<List<Triple<String, String, String>>, List<Triple<String, String, String>>> {
    val front = fields.filter { (key, _, _) ->
        credentialFieldSide(key, visibleFieldsConfigured, visibleFieldKeys, fieldSides) == CREDENTIAL_FIELD_FRONT
    }
    val back = fields.filter { (key, _, _) ->
        credentialFieldSide(key, visibleFieldsConfigured, visibleFieldKeys, fieldSides) == CREDENTIAL_FIELD_BACK
    }
    return front to back
}

internal fun isCredentialValidByExpiry(rawExpiry: String): Boolean {
    val value = rawExpiry.trim()
    // Pusty termin lub opis tekstowy (np. „bezterminowo”, „do odwołania”)
    // nie oznacza utraty ważności. Nieważność wynika wyłącznie z rozpoznanej,
    // kalendarzowej daty, która już upłynęła.
    if (value.isEmpty()) return true

    val polishLocale = java.util.Locale.forLanguageTag("pl-PL")
    val formats = listOf(
        java.time.format.DateTimeFormatter.ofPattern("d-M-uuuu"),
        java.time.format.DateTimeFormatter.ofPattern("d.M.uuuu"),
        java.time.format.DateTimeFormatter.ofPattern("d/M/uuuu"),
        java.time.format.DateTimeFormatter.ofPattern("d MMMM uuuu", polishLocale),
        java.time.format.DateTimeFormatter.ISO_LOCAL_DATE
    )
    val parsed = formats.firstNotNullOfOrNull { formatter ->
        runCatching {
            java.time.LocalDate.parse(value, formatter.withResolverStyle(java.time.format.ResolverStyle.STRICT))
        }.getOrNull()
    }
    // Nieznany format pozostaje wartością tekstową i zgodnie z regułą jest ważny.
    // Dzień wskazany jako ostatni dzień ważności pozostaje ważny do końca tego dnia.
    return parsed == null || !parsed.isBefore(java.time.LocalDate.now())
}

/** Resolves a document-specific status/expiry pair without treating missing data as proof of validity. */
internal fun credentialValidityForDocument(documentKey: String, values: Map<String, String>): Boolean? {
    val statusKeys = when (documentKey) {
        "identity" -> listOf("idStatus", "status")
        "passport" -> listOf("passportStatus", "status")
        "parliament" -> listOf("mpStatus", "status")
        "training" -> listOf("trainingStatus", "status")
        "student" -> listOf("studentStatus", "status")
        "disability" -> listOf("disabilityStatus", "status")
        "professional", "professional_medical", "professional_education", "professional_therapeutic", "professional_other" -> listOf("professionalStatus", "status")
        "church", "church_bishop", "church_archbishop", "church_cardinal", "church_abbot", "church_minister", "church_missionary" -> listOf("churchStatus", "status")
        "family", "organization_family" -> listOf("familyStatus", "status")
        "insurance_vehicle", "insurance_professional", "insurance_private", "insurance_business" -> listOf("insuranceStatus", "status")
        "mission_travel" -> listOf("missionStatus", "status")
        "ehic" -> listOf("ehicStatus", "status")
        "vaccines" -> listOf("vaccineStatus", "status")
        "loyalty", "loyalty_cards" -> listOf("loyaltyStatus", "status")
        "bank_accounts" -> listOf("accountStatus", "status")
        "children" -> listOf("childStatus", "status")
        "civil", "birth_extract", "marriage_extract", "death_extract" -> listOf("civilStatus", "status")
        "entity", "business", "registry", "organization_foundation", "organization_company", "organization_association" -> listOf("registryStatus", "entityStatus", "status")
        else -> listOf("status")
    }
    val expiryKeys = when (documentKey) {
        "identity" -> listOf("idExpiryDate", "expiryDate")
        "passport" -> listOf("passportExpiryDate", "expiryDate")
        "parliament" -> listOf("mpEnd", "expiryDate")
        "training" -> listOf("trainingValidUntil", "expiryDate")
        "student" -> listOf("studentValidity", "expiryDate")
        "disability" -> listOf("disabilityValidity", "expiryDate")
        "professional", "professional_medical", "professional_education", "professional_therapeutic", "professional_other" -> listOf("professionalValidity", "expiryDate")
        "church", "church_bishop", "church_archbishop", "church_cardinal", "church_abbot", "church_minister", "church_missionary" -> listOf("churchValidity", "expiryDate")
        "family", "organization_family" -> listOf("familyExpiryDate", "expiryDate")
        "large_family" -> listOf("largeFamilyExpiry", "expiryDate")
        "disability_card" -> listOf("disabilityCardExpiry", "expiryDate")
        "vehicle_registration" -> listOf("vehicleInspectionDue", "expiryDate")
        "insurance_vehicle", "insurance_professional", "insurance_private", "insurance_business" -> listOf("insuranceEnd", "expiryDate")
        "mission_travel" -> listOf("missionEnd", "expiryDate")
        "ehic" -> listOf("ehicExpiry", "expiryDate")
        "vaccines" -> listOf("vaccineExpiry", "expiryDate")
        "loyalty", "loyalty_cards" -> listOf("loyaltyExpiry", "expiryDate")
        "bank_accounts" -> listOf("accountExpiryDate", "expiryDate")
        "children" -> listOf("childDocumentExpiry", "expiryDate")
        "civil", "birth_extract", "marriage_extract", "death_extract" -> listOf("civilExpiryDate", "expiryDate")
        "entity", "business", "registry", "organization_foundation", "organization_company", "organization_association" -> listOf("registryExpiryDate", "entityExpiryDate", "expiryDate")
        else -> listOf("expiryDate", "validUntil", "documentExpiryDate")
    }
    val status = statusKeys.firstNotNullOfOrNull { key -> values[key]?.trim()?.takeIf { it.isNotEmpty() } }
        ?: values.entries.firstOrNull { (key, value) -> key.endsWith("Status", true) && value.isNotBlank() }?.value.orEmpty()
    val expiry = expiryKeys.firstNotNullOfOrNull { key -> values[key]?.trim()?.takeIf { it.isNotEmpty() } }
        ?: values.entries.firstOrNull { (key, value) ->
            value.isNotBlank() && (key.contains("Expiry", true) || key.endsWith("ValidUntil", true) ||
                key.endsWith("Validity", true) || key.endsWith("ExpiryDate", true))
        }?.value.orEmpty()
    if (status.isBlank() && expiry.isBlank()) return null
    val normalized = status.lowercase(java.util.Locale.forLanguageTag("pl-PL"))
    val explicitlyInvalid = listOf(
        "nieważ", "unieważ", "utrac", "zwróc", "wygas", "zawies", "nieaktywn", "zablok", "zamknięt",
        "expired", "invalid", "revoked", "cancelled"
    ).any { token -> normalized.contains(token) }
    return !explicitlyInvalid && isCredentialValidByExpiry(expiry)
}

internal data class CredentialGraphicElement(
    val id: String,
    val assetId: String = "",
    val caption: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val captionScale: Float = 1f,
    val captionPosition: String = "Po prawej",
    val visible: Boolean = true,
    val tintColor: String = "",
    val captionAlignment: String = "Środek",
    val depthZ: Float = 0.5f,
    val reliefGain: Float = 1f,
    val borderWidth: Float = 2f,
    val borderHeight: Float = 0.65f,
    val borderRadius: Float = 0f
)

internal fun defaultCredentialGraphicElements(settings: LegitimacyPreviewSettings): List<CredentialGraphicElement> =
    if (settings.graphicElementsConfigured || settings.graphicElements.isNotEmpty()) settings.graphicElements
    else listOf(
        CredentialGraphicElement("graphic-1", settings.flagAssetId, x = 0f, y = 0f,
            scale = 2f, rotation = settings.flagRotation, visible = settings.showFlag, depthZ = 0.35f),
        CredentialGraphicElement("graphic-2", settings.crestAssetId,
            caption = settings.crestCaption.ifBlank { "Rzeczpospolita\nPolska" },
            x = 0f, y = 96f, scale = 2f, rotation = settings.crestRotation,
            captionScale = 1.5f, captionPosition = "Po prawej", visible = settings.showCrest, depthZ = 0.75f)
    )

private fun encodeCredentialGraphicElements(elements: List<CredentialGraphicElement>): String =
    JSONArray().apply { elements.forEach { e ->
        put(JSONObject().put("id", e.id).put("assetId", e.assetId).put("caption", e.caption)
            .put("x", e.x).put("y", e.y).put("scale", e.scale).put("rotation", e.rotation)
            .put("captionScale", e.captionScale).put("captionPosition", e.captionPosition).put("visible", e.visible)
            .put("tintColor", e.tintColor).put("captionAlignment", e.captionAlignment).put("depthZ", e.depthZ).put("reliefGain", e.reliefGain).put("borderWidth", e.borderWidth).put("borderHeight", e.borderHeight).put("borderRadius", e.borderRadius))
    } }.toString()

private fun decodeCredentialGraphicElements(raw: String?): List<CredentialGraphicElement> = runCatching {
    val a = JSONArray(raw ?: "[]")
    (0 until a.length()).mapNotNull { i ->
        val e = a.optJSONObject(i) ?: return@mapNotNull null
        CredentialGraphicElement(e.optString("id", "graphic-" + (i + 1)), e.optString("assetId"), e.optString("caption"),
            e.optDouble("x", 0.0).toFloat().coerceIn(-180f, 360f),
            e.optDouble("y", 0.0).toFloat().coerceIn(-180f, 240f),
            e.optDouble("scale", 1.0).toFloat().coerceIn(0.25f, 6f),
            e.optDouble("rotation", 0.0).toFloat().coerceIn(-180f, 180f),
            e.optDouble("captionScale", 1.0).toFloat().coerceIn(0.5f, 4f),
            e.optString("captionPosition", "Po prawej"), e.optBoolean("visible", true),
            e.optString("tintColor", ""), e.optString("captionAlignment", "Środek"),
            e.optDouble("depthZ", 0.5).toFloat().coerceIn(0f, 1f),
            e.optDouble("reliefGain", 1.0).toFloat().coerceIn(0f, 2f),
            e.optDouble("borderWidth", 2.0).toFloat().coerceIn(0f, 8f),
            e.optDouble("borderHeight", 0.65).toFloat().coerceIn(0f, 1f),
            e.optDouble("borderRadius", 0.0).toFloat().coerceIn(0f, 12f))
    }
}.getOrDefault(emptyList())
internal data class LegitimacyPreviewSettings(
    val showCard: Boolean = true,
    val showReverse: Boolean = false,
    val tileBackgroundAssetId: String = "",
    val tileVectorBackgroundAssetId: String = "",
    val showHologram: Boolean = false,
    val hologramAssetId: String = "builtin_drawable_file_00000000db3c820aa85356eab8c60f10",
    val hologramAlpha: Float = 0.46f,
    val hologramOffsetX: Float = 0f,
    val hologramOffsetY: Float = 0f,
    val hologramScale: Float = 1f,
    val tileIconAssetId: String = "",
    val tileVectorMotifId: String = "auto",
    val tileGradientPaletteId: String = "auto",

    val crestAssetId: String = "",
    val flagAssetId: String = "",
    val backgroundAssetId: String = "",
    val logoAssetId: String = "",
    val bumpMapAssetId: String = "",
    val bumpMapConfigured: Boolean = false,
    val bumpMapStrength: Float = 1.0f,
    val bumpMapBitDepth: Int = 8,
    val opticalMapsConfigured: Boolean = false,
    val photoBumpMapAssetId: String = "",
    val crestBumpMapAssetId: String = "",
    val logoBumpMapAssetId: String = "",
    val watermarkBumpMapAssetId: String = "",
    val hologramBumpMapAssetId: String = "",
    val photoBumpStrength: Float = 0.85f,
    val crestBumpStrength: Float = 1.1f,
    val logoBumpStrength: Float = 0.9f,
    val watermarkBumpStrength: Float = 0.55f,
    val hologramBumpStrength: Float = 1.25f,
    val opticalProfileId: String = "balanced",
    val opticalQuality: String = "auto",
    val graphicElements: List<CredentialGraphicElement> = emptyList(),
    val graphicElementsConfigured: Boolean = false,
    val crestCaption: String = "",
    val captionPosition: String = "Po prawej",
    val orientation: String = "PIONOWA",
    val visibleFields: Set<String> = emptySet(),
    val visibleFieldsConfigured: Boolean = false,
    val fieldSides: Map<String, String> = emptyMap(),
    val showPhoto: Boolean = true,
    val showFlag: Boolean = true,
    val showCrest: Boolean = true,
    val showLogo: Boolean = true,
    val showBackground: Boolean = true,
    val graphicScale: Float = 1f,
    val graphicRotation: Float = 0f,
    val graphicOffsetX: Float = 0f,
    val graphicOffsetY: Float = 0f,
    val crestScale: Float = 1f,
    val crestRotation: Float = 0f,
    val crestOffsetX: Float = 0f,
    val crestOffsetY: Float = 0f,
    val flagScale: Float = 1f,
    val flagRotation: Float = 0f,
    val flagOffsetX: Float = 0f,
    val flagOffsetY: Float = 0f,
    val labelScale: Float = 1f,
    val labelRotation: Float = 0f,
    val labelOffsetX: Float = 0f,
    val labelOffsetY: Float = 0f,
    val valueScale: Float = 1f,
    val valueRotation: Float = 0f,
    val valueOffsetX: Float = 0f,
    val valueOffsetY: Float = 0f,
    val fontFamily: String = "sans",
    val fontColor: String = "#FF000000",
    val imageFilter: String = "none",
    val individualAppearanceConfigured: Boolean = false
)


internal val tileVectorMotifOptions = listOf(
    "auto" to "Automatyczny", "0" to "Heraldyczny znak", "1" to "Dokument",
    "2" to "Gmach / rejestr", "3" to "Krzyż", "4" to "Ród / rodzina",
    "5" to "Podróż / świat", "6" to "Edukacja", "7" to "Zdrowie"
)
internal data class TileGradientPalette(val id: String, val label: String, val colors: List<String>)
internal val tileGradientPaletteOptions = listOf(
    TileGradientPalette("auto", "Automatyczny", listOf("#FF0756A5", "#FF078FD0", "#FF42B9D8")),
    TileGradientPalette("azure", "Lazur", listOf("#FF003F87", "#FF1769AA", "#FF5AA6D1")),
    TileGradientPalette("gules", "Czerwień", listOf("#FF790018", "#FFB5122B", "#FFE36A72")),
    TileGradientPalette("sable", "Czerń", listOf("#FF171717", "#FF424242", "#FF777777")),
    TileGradientPalette("vert", "Zieleń", listOf("#FF064B35", "#FF167A50", "#FF71A878")),
    TileGradientPalette("purpure", "Purpura", listOf("#FF4A145F", "#FF762B83", "#FFB27BB5")),
    TileGradientPalette("or", "Złoto", listOf("#FF775000", "#FFB8860B", "#FFE8C66A")),
    TileGradientPalette("argent", "Srebro", listOf("#FF46515B", "#FF89949E", "#FFD5DCE2")),
    TileGradientPalette("murrey", "Morwa", listOf("#FF54133B", "#FF852653", "#FFC47791")),
    TileGradientPalette("tenne", "Tenne", listOf("#FF71330C", "#FFB65B1B", "#FFE1A15A")),
    TileGradientPalette("carnation", "Goździk", listOf("#FF9B315D", "#FFD45B83", "#FFF0A0B4")),
    TileGradientPalette("celeste", "Błękit", listOf("#FF176B83", "#FF3C9FB0", "#FF9AD5D4")),
    TileGradientPalette("copper", "Miedź", listOf("#FF663B2B", "#FF9D6248", "#FFD29A70")),
    TileGradientPalette("olive", "Oliwka", listOf("#FF4D4A16", "#FF85802A", "#FFC4B96B")),
    TileGradientPalette("indigo", "Indygo", listOf("#FF25205F", "#FF4D4696", "#FF9994D0")),
    TileGradientPalette("coral", "Koral", listOf("#FF8F342A", "#FFCE6250", "#FFF0A18A"))
)
private val tileIconChoices = listOf(
    "lib_ic_document" to "Dokument", "lib_ic_account" to "Osoba",
    "lib_ic_credit_card" to "Karta", "lib_ic_folder" to "Folder",
    "lib_ic_medical_record" to "Medyczny", "lib_ic_school" to "Edukacja",
    "lib_ic_building" to "Budynek", "lib_ic_wallet" to "Portfel",
    "lib_ic_fingerprint" to "Odcisk palca", "lib_ic_flag" to "Flaga",
    "tile_ic_student_outline" to "Uczeń / student",
    "tile_ic_disability_outline" to "Niepełnosprawność",
    "tile_ic_church_outline" to "Kościół", "tile_ic_civil_outline" to "Cywilny",
    "tile_ic_business_outline" to "Podmiot / firma",
    "mob_abroad" to "Usługi zagraniczne", "mob_cyber_safety" to "Cyberbezpieczeństwo",
    "mob_document_check" to "Weryfikacja dokumentu", "mob_environment" to "Środowisko",
    "mob_health" to "Zdrowie", "mob_payments" to "Płatności",
    "mob_penalties" to "Mandaty", "mob_pesel_check" to "Weryfikacja PESEL",
    "mob_pesel_lock" to "Zastrzeż PESEL", "mob_ticket" to "Bilety",
    "mob_transport" to "Transport",
    "service_folder" to "Folder usług", "service_pesel_check" to "Kontrola PESEL",
    "service_pesel_lock" to "Blokada PESEL", "service_prescription" to "Recepta",
    "service_profile" to "Profil", "service_ticket" to "Bilet"
)

internal const val GLOBAL_LEGITIMACY_APPEARANCE_KEY = "credential_template_global"

private const val BUILTIN_BACKGROUND_PREFIX = "builtin:"
private val builtInCredentialBackgrounds = listOf(
    "tlo_legitymacji_brazowe" to "Tło legitymacji — brązowe",
    "tlo_legitymacji_niebieskie" to "Tło legitymacji — niebieskie",
    "tlo_legitymacji_szare" to "Tło legitymacji — szare",
    "tlo_legitymacji_zielone" to "Tło legitymacji — zielone",
    "tlo_pionowe_oryginal" to "Tło pionowe — oryginalne",
    "tlo_poziome_oryginal" to "Tło poziome — oryginalne",
    "tlo_znak_wodny_pionowe" to "Znak wodny — pionowy",
    "tlo_znak_wodny_poziome" to "Znak wodny — poziomy",
    "file_000000000480820ab196baceb9149967" to "Wzór firmowy 01",
    "file_0000000009b8820abb055566e7a0d510" to "Wzór firmowy 02",
    "file_000000000fcc820a9f7e3c368750a9f5" to "Wzór firmowy 03",
    "file_00000000311c8246ad9be95179179050" to "Wzór firmowy 04",
    "file_0000000035e081f4a0a7990b576e5398" to "Wzór firmowy 05",
    "file_0000000041a881f4a930bd827168a8fa" to "Wzór firmowy 06",
    "file_00000000532082108d561dcd2385f8f9" to "Wzór firmowy 07",
    "file_000000005f44820abb5e05d54fcff000" to "Wzór firmowy 08",
    "file_0000000064c88210af96e02cb0511406" to "Wzór firmowy 09",
    "file_0000000068bc82108afd8c3f9a7876bf" to "Wzór firmowy 10",
    "file_0000000073d88210a0cf298c8b74878b" to "Wzór firmowy 11",
    "file_000000007db0820a9085e7c796d4701a" to "Wzór firmowy 12",
    "file_000000007f3c820a942cfb69396276d6" to "Wzór firmowy 13",
    "file_00000000818c8210b6fe5da7d5c5f9f1" to "Wzór firmowy 14",
    "file_000000008608820c90a96b72e9bb83ac" to "Wzór firmowy 15",
    "file_0000000088f0821083e4160489338d4d" to "Wzór firmowy 16",
    "file_0000000089ac81f690fed3eb6a132e54" to "Wzór firmowy 17",
    "file_0000000091148210832c52e04697ec21" to "Wzór firmowy 18",
    "file_00000000924c820abedccdc4a7f1d5be" to "Wzór firmowy 19",
    "file_0000000092f082109e9799ec12a74c01" to "Wzór firmowy 20",
    "file_000000009c9881f4815513656695564d" to "Wzór firmowy 21",
    "file_000000009d10820a995d6315d156b72e" to "Wzór firmowy 22",
    "file_00000000a704820a841a6bda2c3223cb" to "Wzór firmowy 23",
    "file_00000000b02082109be48ee61b0e7c96" to "Wzór firmowy 24",
    "file_00000000b0cc81f69235793665bc9eff" to "Wzór firmowy 25",
    "file_00000000c0f081f5990d08be15bbf139" to "Wzór firmowy 26",
    "file_00000000d43881f6b46d4ea66bdeb1fd" to "Wzór firmowy 27",
    "file_00000000d588820a9b141a8f2f8df7c5" to "Wzór firmowy 28",
    "file_00000000e0e4820a839fa3184993f41b" to "Wzór firmowy 29",
    "file_00000000e6d88210b265ef420ff089cd" to "Wzór firmowy 30",
    "file_00000000e8948210a70bd85e83a2e205" to "Wzór firmowy 31",
    "file_00000000e92482108cb3b56796451794" to "Wzór firmowy 32",
    "file_00000000f5b0820a9499b70ab02da04b" to "Wzór firmowy 33"
)

internal fun credentialBackgroundResourceId(context: Context, assetId: String): Int? {
    val resourceName = assetId.takeIf { it.startsWith(BUILTIN_BACKGROUND_PREFIX) }
        ?.removePrefix(BUILTIN_BACKGROUND_PREFIX) ?: return null
    return context.resources.getIdentifier(resourceName, "drawable", context.packageName)
        .takeIf { it != 0 }
}


internal fun mergeSharedLegitimacyAppearance(
    document: LegitimacyPreviewSettings,
    shared: LegitimacyPreviewSettings
): LegitimacyPreviewSettings {
    // Wspólny układ i geometria są nadrzędne dla każdej legitymacji.
    // Gdy skonfigurowano wspólny zestaw elementów graficznych, jego zasoby
    // zastępują zasoby dokumentu. Sam wspólny układ nie narusza identyfikacji
    // graficznej przypisanej do konkretnego dokumentu.
    val sharedGraphicsConfigured = shared.graphicElementsConfigured || shared.graphicElements.isNotEmpty()
    return document.copy(
        showReverse = shared.showReverse,
        orientation = shared.orientation,
        showPhoto = shared.showPhoto,
        showFlag = shared.showFlag,
        showCrest = shared.showCrest,
        showLogo = shared.showLogo,
        showBackground = shared.showBackground,
        crestAssetId = if (sharedGraphicsConfigured && shared.crestAssetId.isNotBlank()) shared.crestAssetId else document.crestAssetId.ifBlank { shared.crestAssetId },
        flagAssetId = if (sharedGraphicsConfigured && shared.flagAssetId.isNotBlank()) shared.flagAssetId else document.flagAssetId.ifBlank { shared.flagAssetId },
        backgroundAssetId = if (sharedGraphicsConfigured && shared.backgroundAssetId.isNotBlank()) shared.backgroundAssetId else document.backgroundAssetId.ifBlank { shared.backgroundAssetId },
        logoAssetId = if (sharedGraphicsConfigured && shared.logoAssetId.isNotBlank()) shared.logoAssetId else document.logoAssetId.ifBlank { shared.logoAssetId },
        graphicScale = shared.graphicScale,
        graphicRotation = shared.graphicRotation,
        graphicOffsetX = shared.graphicOffsetX,
        graphicOffsetY = shared.graphicOffsetY,
        crestScale = shared.crestScale,
        crestRotation = shared.crestRotation,
        crestOffsetX = shared.crestOffsetX,
        crestOffsetY = shared.crestOffsetY,
        flagScale = shared.flagScale,
        flagRotation = shared.flagRotation,
        flagOffsetX = shared.flagOffsetX,
        flagOffsetY = shared.flagOffsetY,
        labelScale = shared.labelScale,
        labelRotation = shared.labelRotation,
        labelOffsetX = shared.labelOffsetX,
        labelOffsetY = shared.labelOffsetY,
        valueScale = shared.valueScale,
        valueRotation = shared.valueRotation,
        valueOffsetX = shared.valueOffsetX,
        valueOffsetY = shared.valueOffsetY,
        fontFamily = shared.fontFamily,
        fontColor = document.fontColor.ifBlank { shared.fontColor },
        bumpMapAssetId = if (document.bumpMapConfigured) document.bumpMapAssetId else shared.bumpMapAssetId,
        bumpMapConfigured = document.bumpMapConfigured || shared.bumpMapConfigured,
        bumpMapStrength = if (document.bumpMapConfigured) document.bumpMapStrength else shared.bumpMapStrength,
        bumpMapBitDepth = shared.bumpMapBitDepth,
        photoBumpMapAssetId = if (document.opticalMapsConfigured) document.photoBumpMapAssetId else shared.photoBumpMapAssetId,
        crestBumpMapAssetId = if (document.opticalMapsConfigured) document.crestBumpMapAssetId else shared.crestBumpMapAssetId,
        logoBumpMapAssetId = if (document.opticalMapsConfigured) document.logoBumpMapAssetId else shared.logoBumpMapAssetId,
        watermarkBumpMapAssetId = if (document.opticalMapsConfigured) document.watermarkBumpMapAssetId else shared.watermarkBumpMapAssetId,
        hologramBumpMapAssetId = if (document.opticalMapsConfigured) document.hologramBumpMapAssetId else shared.hologramBumpMapAssetId,
        photoBumpStrength = if (document.opticalMapsConfigured) document.photoBumpStrength else shared.photoBumpStrength,
        crestBumpStrength = if (document.opticalMapsConfigured) document.crestBumpStrength else shared.crestBumpStrength,
        logoBumpStrength = if (document.opticalMapsConfigured) document.logoBumpStrength else shared.logoBumpStrength,
        watermarkBumpStrength = if (document.opticalMapsConfigured) document.watermarkBumpStrength else shared.watermarkBumpStrength,
        hologramBumpStrength = if (document.opticalMapsConfigured) document.hologramBumpStrength else shared.hologramBumpStrength,
        opticalProfileId = if (document.opticalMapsConfigured) document.opticalProfileId else shared.opticalProfileId,
        opticalQuality = if (document.opticalMapsConfigured) document.opticalQuality else shared.opticalQuality,
        opticalMapsConfigured = document.opticalMapsConfigured || shared.opticalMapsConfigured,
        imageFilter = shared.imageFilter,
        graphicElements = shared.graphicElements,
        graphicElementsConfigured = shared.graphicElementsConfigured
    )
}

internal object LegitimacyPreviewSettingsStore {
    private const val PREFS = "legitimacy_preview_preferences"

    fun load(context: Context, key: String): LegitimacyPreviewSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val storedVisibleFields = p.getStringSet("${key}_visible_fields", emptySet())?.toSet().orEmpty()
        val storedFieldSides = p.getStringSet("${key}_field_sides", emptySet()).orEmpty().mapNotNull { entry ->
            val separator = entry.lastIndexOf("::")
            if (separator <= 0) null else entry.substring(0, separator) to entry.substring(separator + 2)
        }.toMap()
        return LegitimacyPreviewSettings(
            showCard = p.getBoolean("${key}_show_card", true),
            showReverse = p.getBoolean("${key}_show_reverse", false),
            tileBackgroundAssetId = p.getString("${key}_tile_background", "").orEmpty(),
            tileVectorBackgroundAssetId = p.getString("${key}_tile_vector_background", "").orEmpty(),
            showHologram = p.getBoolean("${key}_show_hologram", false),
            hologramAssetId = p.getString("${key}_hologram_asset", "builtin_drawable_file_00000000db3c820aa85356eab8c60f10").orEmpty(),
            hologramAlpha = p.getFloat("${key}_hologram_alpha", 0.46f),
            hologramOffsetX = p.getFloat("${key}_hologram_x", 0f),
            hologramOffsetY = p.getFloat("${key}_hologram_y", 0f),
            hologramScale = p.getFloat("${key}_hologram_scale", 1f),
            tileIconAssetId = p.getString("${key}_tile_icon", "").orEmpty(),
            tileVectorMotifId = p.getString("${key}_tile_vector_motif", "auto").orEmpty(),
            tileGradientPaletteId = p.getString("${key}_tile_gradient_palette", "auto").orEmpty(),
            crestAssetId = p.getString("${key}_crest", "").orEmpty(),
            flagAssetId = p.getString("${key}_flag", "").orEmpty(),
            backgroundAssetId = p.getString("${key}_background", "").orEmpty(),
            logoAssetId = p.getString("${key}_logo", "").orEmpty(),
            bumpMapAssetId = p.getString("${key}_bump_map_asset", "").orEmpty(),
            bumpMapConfigured = p.getBoolean("${key}_bump_map_configured", false),
            bumpMapStrength = p.getFloat("${key}_bump_map_strength", 1.0f).coerceIn(0f, 2.5f),
            bumpMapBitDepth = p.getInt("${key}_bump_map_bit_depth", 8).let { if (it in setOf(4, 6, 8)) it else 8 },
            opticalMapsConfigured = p.getBoolean("${key}_optical_maps_configured", false),
            photoBumpMapAssetId = p.getString("${key}_photo_bump_asset", "").orEmpty(),
            crestBumpMapAssetId = p.getString("${key}_crest_bump_asset", "").orEmpty(),
            logoBumpMapAssetId = p.getString("${key}_logo_bump_asset", "").orEmpty(),
            watermarkBumpMapAssetId = p.getString("${key}_watermark_bump_asset", "").orEmpty(),
            hologramBumpMapAssetId = p.getString("${key}_hologram_bump_asset", "").orEmpty(),
            photoBumpStrength = p.getFloat("${key}_photo_bump_strength", 0.85f).coerceIn(0f, 2.5f),
            crestBumpStrength = p.getFloat("${key}_crest_bump_strength", 1.1f).coerceIn(0f, 2.5f),
            logoBumpStrength = p.getFloat("${key}_logo_bump_strength", 0.9f).coerceIn(0f, 2.5f),
            watermarkBumpStrength = p.getFloat("${key}_watermark_bump_strength", 0.55f).coerceIn(0f, 2.5f),
            hologramBumpStrength = p.getFloat("${key}_hologram_bump_strength", 1.25f).coerceIn(0f, 2.5f),
            opticalProfileId = p.getString("${key}_optical_profile", "balanced").orEmpty(),
            opticalQuality = p.getString("${key}_optical_quality", "auto").orEmpty(),
            graphicElements = decodeCredentialGraphicElements(p.getString("${key}_graphic_elements", null)),
            graphicElementsConfigured = p.getBoolean("${key}_graphic_elements_configured", false),
            crestCaption = p.getString("${key}_caption", "").orEmpty(),
            captionPosition = p.getString("${key}_caption_position", "Po prawej").orEmpty(),
            orientation = p.getString("${key}_orientation", "PIONOWA").orEmpty(),
            visibleFields = storedVisibleFields,
            visibleFieldsConfigured = p.getBoolean("${key}_visible_fields_configured", storedVisibleFields.isNotEmpty()),
            fieldSides = storedFieldSides,
            showPhoto = p.getBoolean("${key}_show_photo", true),
            showFlag = p.getBoolean("${key}_show_flag", true),
            showCrest = p.getBoolean("${key}_show_crest", true),
            showLogo = p.getBoolean("${key}_show_logo", true),
            showBackground = p.getBoolean("${key}_show_background", true),
            graphicScale = p.getFloat("${key}_graphic_scale", 1f),
            graphicRotation = p.getFloat("${key}_graphic_rotation", 0f),
            graphicOffsetX = p.getFloat("${key}_graphic_x", 0f),
            graphicOffsetY = p.getFloat("${key}_graphic_y", 0f),
            crestScale = p.getFloat("${key}_crest_scale", p.getFloat("${key}_graphic_scale", 1f)),
            crestRotation = p.getFloat("${key}_crest_rotation", p.getFloat("${key}_graphic_rotation", 0f)),
            crestOffsetX = p.getFloat("${key}_crest_x", p.getFloat("${key}_graphic_x", 0f)),
            crestOffsetY = p.getFloat("${key}_crest_y", p.getFloat("${key}_graphic_y", 0f)),
            flagScale = p.getFloat("${key}_flag_scale", p.getFloat("${key}_graphic_scale", 1f)),
            flagRotation = p.getFloat("${key}_flag_rotation", p.getFloat("${key}_graphic_rotation", 0f)),
            flagOffsetX = p.getFloat("${key}_flag_x", 0f),
            flagOffsetY = p.getFloat("${key}_flag_y", 0f),
            labelScale = p.getFloat("${key}_label_scale", 1f),
            labelRotation = p.getFloat("${key}_label_rotation", 0f),
            labelOffsetX = p.getFloat("${key}_label_x", 0f),
            labelOffsetY = p.getFloat("${key}_label_y", 0f),
            valueScale = p.getFloat("${key}_value_scale", 1f),
            valueRotation = p.getFloat("${key}_value_rotation", 0f),
            valueOffsetX = p.getFloat("${key}_value_x", 0f),
            valueOffsetY = p.getFloat("${key}_value_y", 0f),
            fontFamily = p.getString("${key}_font_family", "sans").orEmpty(),
            fontColor = p.getString("${key}_font_color", if (key == GLOBAL_LEGITIMACY_APPEARANCE_KEY) "#FF000000" else "").orEmpty(),
            imageFilter = p.getString("${key}_image_filter", "none").orEmpty(),
            individualAppearanceConfigured = p.getBoolean("${key}_individual_appearance_configured", false)
        )
    }

    fun save(context: Context, key: String, value: LegitimacyPreviewSettings) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (key == GLOBAL_LEGITIMACY_APPEARANCE_KEY) {
            // Jeden globalny zestaw parametrów geometrii i typografii wzoru.
            editor.putBoolean("${key}_show_card", value.showCard)
                .putBoolean("${key}_show_reverse", value.showReverse)
                .putString("${key}_tile_background", value.tileBackgroundAssetId)
                .putString("${key}_tile_vector_background", value.tileVectorBackgroundAssetId)
                .putString("global_document_tile_vector_background", value.tileVectorBackgroundAssetId)
                .putBoolean("${key}_show_hologram", value.showHologram)
                .putFloat("${key}_hologram_alpha", value.hologramAlpha)
                .putString("${key}_hologram_asset", value.hologramAssetId)
                .putFloat("${key}_hologram_x", value.hologramOffsetX)
                .putFloat("${key}_hologram_y", value.hologramOffsetY)
                .putFloat("${key}_hologram_scale", value.hologramScale)
                .putString("${key}_orientation", value.orientation)
                .putBoolean("${key}_show_photo", value.showPhoto)
                .putBoolean("${key}_show_flag", value.showFlag)
                .putBoolean("${key}_show_crest", value.showCrest)
                .putBoolean("${key}_show_logo", value.showLogo)
                .putBoolean("${key}_show_background", value.showBackground)
                .putFloat("${key}_graphic_scale", value.graphicScale)
                .putFloat("${key}_graphic_rotation", value.graphicRotation)
                .putFloat("${key}_graphic_x", value.graphicOffsetX)
                .putFloat("${key}_graphic_y", value.graphicOffsetY)
                .putFloat("${key}_crest_scale", value.crestScale)
                .putFloat("${key}_crest_rotation", value.crestRotation)
                .putFloat("${key}_crest_x", value.crestOffsetX)
                .putFloat("${key}_crest_y", value.crestOffsetY)
                .putFloat("${key}_flag_scale", value.flagScale)
                .putFloat("${key}_flag_rotation", value.flagRotation)
                .putFloat("${key}_flag_x", value.flagOffsetX)
                .putFloat("${key}_flag_y", value.flagOffsetY)
                .putFloat("${key}_label_scale", value.labelScale)
                .putFloat("${key}_label_rotation", value.labelRotation)
                .putFloat("${key}_label_x", value.labelOffsetX)
                .putFloat("${key}_label_y", value.labelOffsetY)
                .putFloat("${key}_value_scale", value.valueScale)
                .putFloat("${key}_value_rotation", value.valueRotation)
                .putFloat("${key}_value_x", value.valueOffsetX)
                .putFloat("${key}_value_y", value.valueOffsetY)
                .putString("${key}_font_family", value.fontFamily)
                .putString("${key}_font_color", value.fontColor)
                .putString("${key}_graphic_elements", encodeCredentialGraphicElements(value.graphicElements))
                .putString("${key}_bump_map_asset", value.bumpMapAssetId)
                .putBoolean("${key}_bump_map_configured", value.bumpMapConfigured)
                .putFloat("${key}_bump_map_strength", value.bumpMapStrength)
                .putInt("${key}_bump_map_bit_depth", value.bumpMapBitDepth)
                .putBoolean("${key}_optical_maps_configured", value.opticalMapsConfigured)
                .putString("${key}_photo_bump_asset", value.photoBumpMapAssetId)
                .putString("${key}_crest_bump_asset", value.crestBumpMapAssetId)
                .putString("${key}_logo_bump_asset", value.logoBumpMapAssetId)
                .putString("${key}_watermark_bump_asset", value.watermarkBumpMapAssetId)
                .putString("${key}_hologram_bump_asset", value.hologramBumpMapAssetId)
                .putFloat("${key}_photo_bump_strength", value.photoBumpStrength)
                .putFloat("${key}_crest_bump_strength", value.crestBumpStrength)
                .putFloat("${key}_logo_bump_strength", value.logoBumpStrength)
                .putFloat("${key}_watermark_bump_strength", value.watermarkBumpStrength)
                .putFloat("${key}_hologram_bump_strength", value.hologramBumpStrength)
                .putString("${key}_optical_profile", value.opticalProfileId)
                .putString("${key}_optical_quality", value.opticalQuality)
                .putBoolean("${key}_graphic_elements_configured", value.graphicElementsConfigured)
                .putString("${key}_image_filter", value.imageFilter)
            listOf("crest", "flag", "background", "logo", "caption", "caption_position").forEach {
                editor.remove("${key}_$it")
            }
        } else {
            // W ustawieniach dokumentu zapisujemy wyłącznie przypisane mu zasoby.
            editor.putString("${key}_crest", value.crestAssetId)
                .putString("${key}_flag", value.flagAssetId)
                .putString("${key}_background", value.backgroundAssetId)
                .putString("${key}_tile_background", value.tileBackgroundAssetId)
                .putString("${key}_tile_vector_background", value.tileVectorBackgroundAssetId)
                .putBoolean("${key}_show_hologram", value.showHologram)
                .putFloat("${key}_hologram_alpha", value.hologramAlpha)
                .putString("${key}_hologram_asset", value.hologramAssetId)
                .putFloat("${key}_hologram_x", value.hologramOffsetX)
                .putFloat("${key}_hologram_y", value.hologramOffsetY)
                .putFloat("${key}_hologram_scale", value.hologramScale)
                .putString("${key}_tile_icon", value.tileIconAssetId)
                .putString("${key}_tile_vector_motif", value.tileVectorMotifId)
                .putString("${key}_tile_gradient_palette", value.tileGradientPaletteId)
                .putString("${key}_logo", value.logoAssetId)
                .putString("${key}_bump_map_asset", value.bumpMapAssetId)
                .putBoolean("${key}_bump_map_configured", value.bumpMapConfigured)
                .putFloat("${key}_bump_map_strength", value.bumpMapStrength)
                .putBoolean("${key}_optical_maps_configured", value.opticalMapsConfigured)
                .putString("${key}_photo_bump_asset", value.photoBumpMapAssetId)
                .putString("${key}_crest_bump_asset", value.crestBumpMapAssetId)
                .putString("${key}_logo_bump_asset", value.logoBumpMapAssetId)
                .putString("${key}_watermark_bump_asset", value.watermarkBumpMapAssetId)
                .putString("${key}_hologram_bump_asset", value.hologramBumpMapAssetId)
                .putFloat("${key}_photo_bump_strength", value.photoBumpStrength)
                .putFloat("${key}_crest_bump_strength", value.crestBumpStrength)
                .putFloat("${key}_logo_bump_strength", value.logoBumpStrength)
                .putFloat("${key}_watermark_bump_strength", value.watermarkBumpStrength)
                .putFloat("${key}_hologram_bump_strength", value.hologramBumpStrength)
                .putString("${key}_optical_profile", value.opticalProfileId)
                .putString("${key}_optical_quality", value.opticalQuality)
                .putString("${key}_graphic_elements", encodeCredentialGraphicElements(value.graphicElements))
                .putString("${key}_caption", value.crestCaption)
                .putString("${key}_caption_position", value.captionPosition)
                .putStringSet("${key}_visible_fields", value.visibleFields)
                .putBoolean("${key}_visible_fields_configured", value.visibleFieldsConfigured)
                .putStringSet("${key}_field_sides", value.fieldSides.map { (field, side) -> "${field}::${side}" }.toSet())
                .putString("${key}_font_color", value.fontColor)
                .putBoolean("${key}_individual_appearance_configured", value.individualAppearanceConfigured)
                .putBoolean("${key}_show_card", value.showCard)
                .putBoolean("${key}_show_reverse", value.showReverse)
                .putString("${key}_orientation", value.orientation)
                .putBoolean("${key}_show_photo", value.showPhoto)
                .putBoolean("${key}_show_flag", value.showFlag)
                .putBoolean("${key}_show_crest", value.showCrest)
                .putBoolean("${key}_show_logo", value.showLogo)
                .putBoolean("${key}_show_background", value.showBackground)
                .putFloat("${key}_graphic_scale", value.graphicScale)
                .putFloat("${key}_graphic_rotation", value.graphicRotation)
                .putFloat("${key}_graphic_x", value.graphicOffsetX)
                .putFloat("${key}_graphic_y", value.graphicOffsetY)
                .putFloat("${key}_crest_scale", value.crestScale)
                .putFloat("${key}_crest_rotation", value.crestRotation)
                .putFloat("${key}_crest_x", value.crestOffsetX)
                .putFloat("${key}_crest_y", value.crestOffsetY)
                .putFloat("${key}_flag_scale", value.flagScale)
                .putFloat("${key}_flag_rotation", value.flagRotation)
                .putFloat("${key}_flag_x", value.flagOffsetX)
                .putFloat("${key}_flag_y", value.flagOffsetY)
                .putFloat("${key}_label_scale", value.labelScale)
                .putFloat("${key}_label_rotation", value.labelRotation)
                .putFloat("${key}_label_x", value.labelOffsetX)
                .putFloat("${key}_label_y", value.labelOffsetY)
                .putFloat("${key}_value_scale", value.valueScale)
                .putFloat("${key}_value_rotation", value.valueRotation)
                .putFloat("${key}_value_x", value.valueOffsetX)
                .putFloat("${key}_value_y", value.valueOffsetY)
                .putString("${key}_font_family", value.fontFamily)
                .putString("${key}_image_filter", value.imageFilter)
            // Parametry wzoru indywidualnego są zapisywane powyżej i nie mogą być usuwane.
            if (value.tileVectorBackgroundAssetId.isBlank()) {
                editor.remove("${key}_tile_vector_background")
            } else {
                editor.putString("${key}_tile_vector_background", value.tileVectorBackgroundAssetId)
            }
        }
        check(editor.commit()) { "Nie udało się zapisać ustawień wyglądu legitymacji." }
    }

    /** Serializes every per-document layout preference into the vCard archive. */
    fun exportAll(context: Context): Map<String, String> {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return preferences.all.mapNotNull { (key, value) ->
            val encoded = when (value) {
                is Boolean -> "b:" + value.toString()
                is String -> "s:" + value
                is Set<*> -> "a:" + org.json.JSONArray(value.filterIsInstance<String>()).toString()
                else -> null
            }
            encoded?.let { "cs_$key" to it }
        }.toMap()
    }

    /** Restores only recognized credential-setting values; unrelated profile fields are untouched. */
    fun importAll(context: Context, values: Map<String, String>) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        values.filterKeys { it.startsWith("cs_") }.forEach { (archiveKey, encoded) ->
            val key = archiveKey.removePrefix("cs_")
            require(key.matches(Regex("[A-Za-z0-9_-]{1,96}"))) { "Nieprawidłowy klucz ustawienia legitymacji." }
            when {
                encoded.startsWith("b:") -> editor.putBoolean(key, encoded.removePrefix("b:").toBooleanStrict())
                encoded.startsWith("s:") -> editor.putString(key, encoded.removePrefix("s:"))
                encoded.startsWith("a:") -> {
                    val json = org.json.JSONArray(encoded.removePrefix("a:"))
                    editor.putStringSet(key, (0 until json.length()).map { json.getString(it) }.toSet())
                }
                else -> error("Nieobsługiwany format ustawienia legitymacji: $key")
            }
        }
        check(editor.commit()) { "Nie udało się przywrócić ustawień legitymacji." }
    }
}

@Composable
internal fun rememberLegitimacyPreviewSettings(documentKey: String): MutableState<LegitimacyPreviewSettings> {
    val context = LocalContext.current
    val state = remember(documentKey) {
        mutableStateOf(
            if (documentKey == GLOBAL_LEGITIMACY_APPEARANCE_KEY) {
                LegitimacyPreviewSettingsStore.load(context, documentKey)
            } else {
                mergeSharedLegitimacyAppearance(
                    LegitimacyPreviewSettingsStore.load(context, documentKey),
                    LegitimacyPreviewSettingsStore.load(context, GLOBAL_LEGITIMACY_APPEARANCE_KEY)
                )
            }
        )
    }
    return state
}


@Composable
private fun CollapsibleGraphicSettings(title: String, content: @Composable () -> Unit) {
    val expanded = androidx.compose.runtime.saveable.rememberSaveable(title) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth().clickable { expanded.value = !expanded.value }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text(if (expanded.value) "−" else "+")
        }
        if (expanded.value) content()
    }
}

@Composable
private fun OpticalMapEditor(
    title: String,
    strength: Float,
    onChange: (Float) -> Unit
) {
    CollapsibleGraphicSettings("$title — proceduralny relief 8-bit") {
        Text(
            "Mapa wysokości 256 poziomów powstaje automatycznie z aktualnej grafiki i jej obramowania. " +
                "Zmiana położenia urządzenia aktualizuje oświetlenie, bez wczytywania zewnętrznych map.",
            style = MaterialTheme.typography.bodySmall
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Siła reliefu: " + "%.2f".format(strength), modifier = Modifier.weight(1f))
            TextButton(onClick = { onChange(0f) }) { Text("Wyłącz") }
            TextButton(onClick = { onChange(1f) }) { Text("Reset") }
        }
        Slider(value = strength, onValueChange = onChange, valueRange = 0f..2.5f)
    }
}
@Composable
private fun GraphicAssetPreviewGrid(
    title: String,
    selectedId: String,
    choices: List<Triple<String, String, Bitmap?>>,
    onSelect: (String) -> Unit
) {
    val expanded = androidx.compose.runtime.saveable.rememberSaveable(title) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().clickable { expanded.value = !expanded.value }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (expanded.value) "−" else "+")
        }
        if (expanded.value) choices.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (id, label, bitmap) ->
                    Card(
                        modifier = Modifier.weight(1f).clickable { onSelect(id) },
                        border = androidx.compose.foundation.BorderStroke(
                            if (id == selectedId) 2.dp else 1.dp,
                            if (id == selectedId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(7.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (bitmap != null) {
                                Image(bitmap.asImageBitmap(), contentDescription = label,
                                    modifier = Modifier.fillMaxWidth().height(120.dp).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Fit)
                            } else {
                                Box(Modifier.fillMaxWidth().height(120.dp).background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center) {
                                    Text("Domyślne", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2)
                            if (id == selectedId) Text("Wybrano", color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun previewThumbnail(context: Context, assetId: String): Bitmap? {
    val bitmap = if (assetId.startsWith(BUILTIN_BACKGROUND_PREFIX)) {
        val resourceName = assetId.removePrefix(BUILTIN_BACKGROUND_PREFIX)
        val resourceId = context.resources.getIdentifier(resourceName, "drawable", context.packageName)
        resourceId.takeIf { it != 0 }?.let {
            BitmapFactory.decodeResource(context.resources, it, BitmapFactory.Options().apply { inSampleSize = 8 })
        }
    } else DocumentBrandStore.preview(context, assetId)
    bitmap ?: return null
    val maxEdge = 360
    if (bitmap.width <= maxEdge && bitmap.height <= maxEdge) return bitmap
    val scale = maxEdge.toFloat() / maxOf(bitmap.width, bitmap.height)
    val thumbnail = Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1),
        (bitmap.height * scale).toInt().coerceAtLeast(1), true)
    if (thumbnail !== bitmap) bitmap.recycle()
    return thumbnail
}
@Composable
internal fun LegitimacyPreviewSettingsPanel(
    documentKey: String,
    settings: LegitimacyPreviewSettings,
    onChange: (LegitimacyPreviewSettings) -> Unit,
    assetRevision: Int = 0,
    assetSelectionOnly: Boolean = false,
    showCredentialPreview: Boolean = true
) {
    val context = LocalContext.current
    var individualFontColor by remember(documentKey) { mutableStateOf(LegitimacyPreviewSettingsStore.load(context, documentKey).fontColor) }
    var assets by remember(documentKey) { mutableStateOf(DocumentBrandStore.list(context)) }
    var crestMenu by remember { mutableStateOf(false) }
    var flagMenu by remember { mutableStateOf(false) }
    var backgroundMenu by remember { mutableStateOf(false) }
    var logoMenu by remember { mutableStateOf(false) }
    var positionMenu by remember { mutableStateOf(false) }
    var importKind by remember { mutableStateOf("Herb") }
    var selectedGraphicSlot by remember { mutableStateOf("graphic-1") }
    var expandedGraphicId by remember(documentKey) { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }

    fun update(value: LegitimacyPreviewSettings) {
        val withGraphicList = if (!assetSelectionOnly && documentKey == GLOBAL_LEGITIMACY_APPEARANCE_KEY &&
            value.graphicElements != settings.graphicElements) value.copy(graphicElementsConfigured = true) else value
        val persisted = if (assetSelectionOnly) withGraphicList.copy(fontColor = individualFontColor)
            else if (documentKey != GLOBAL_LEGITIMACY_APPEARANCE_KEY) withGraphicList.copy(individualAppearanceConfigured = true)
            else withGraphicList
        LegitimacyPreviewSettingsStore.save(context, documentKey, persisted)
        val effective = if (assetSelectionOnly && individualFontColor.isBlank()) {
            value.copy(fontColor = LegitimacyPreviewSettingsStore.load(context, GLOBAL_LEGITIMACY_APPEARANCE_KEY).fontColor)
        } else if (assetSelectionOnly) value.copy(fontColor = individualFontColor) else persisted
        onChange(effective)
    }

    fun updateFontColor(color: String) {
        if (assetSelectionOnly) individualFontColor = color
        update(settings.copy(fontColor = color))
    }

    fun selectOrientation(target: String) {
        update(settings.copy(orientation = target))
    }

    val crestPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            DocumentBrandStore.import(context, uri, "legitimacy:$documentKey", "Herb", "Herb legitymacji")
        }.onSuccess {
            assets = DocumentBrandStore.list(context)
            val imported = assets.lastOrNull { it.owner == "legitimacy:$documentKey" && it.kind == "Herb" }
            if (imported != null) update(settings.copy(crestAssetId = imported.id))
            message = "Wczytano herb. Ustawienie zapisano."
        }.onFailure { message = "Nie udało się wczytać herbu: ${it.message ?: "błąd"}" }
    }
    val flagPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            DocumentBrandStore.import(context, uri, "legitimacy:$documentKey", "Flaga", "Flaga legitymacji")
        }.onSuccess {
            assets = DocumentBrandStore.list(context)
            val imported = assets.lastOrNull { it.owner == "legitimacy:$documentKey" && it.kind == "Flaga" }
            if (imported != null) update(settings.copy(flagAssetId = imported.id))
            message = "Wczytano flagę. Ustawienie zapisano."
        }.onFailure { message = "Nie udało się wczytać flagi: ${it.message ?: "błąd"}" }
    }

    val genericGraphicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            DocumentBrandStore.import(context, uri, "legitimacy:$documentKey", "Logo", "Element graficzny legitymacji")
        }.onSuccess {
            assets = DocumentBrandStore.list(context)
            val imported = assets.lastOrNull { it.owner == "legitimacy:$documentKey" && it.kind == "Logo" }
            if (imported != null) {
                val current = defaultCredentialGraphicElements(settings).toMutableList()
                val index = current.indexOfFirst { it.id == selectedGraphicSlot }.takeIf { it >= 0 } ?: 0
                current[index] = current[index].copy(assetId = imported.id)
                update(settings.copy(graphicElements = current))
            }
            message = "Dodano grafikę do wybranego elementu."
        }.onFailure { message = "Nie udało się wczytać grafiki: ${it.message ?: "błąd"}" }
    }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->        if (uri != null) runCatching {
            DocumentBrandStore.import(context, uri, "legitimacy:${documentKey}", "Logo", "Logo wystawcy")
        }.onSuccess {
            assets = DocumentBrandStore.list(context)
            val imported = assets.lastOrNull { it.owner == "legitimacy:${documentKey}" && it.kind == "Logo" }
            if (imported != null) update(settings.copy(logoAssetId = imported.id))
            message = "Wczytano logo. Ustawienie zapisano."
        }.onFailure { message = "Nie udało się wczytać logo." }
    }

    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            DocumentBrandStore.import(context, uri, "legitimacy:$documentKey", "Tło dokumentu", "Tło legitymacji")
        }.onSuccess {
            assets = DocumentBrandStore.list(context)
            val imported = assets.lastOrNull { it.owner == "legitimacy:$documentKey" && it.kind == "Tło dokumentu" }
            if (imported != null) update(settings.copy(backgroundAssetId = imported.id))
            message = "Wczytano tło legitymacji. Ustawienie zapisano."
        }.onFailure { message = "Nie udało się wczytać tła: ${it.message ?: "błąd"}" }
    }

    val tileBackgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            DocumentBrandStore.import(context, uri, "legitimacy:$documentKey", "Tło kafelka", "Tło kafelka dokumentu")
        }.onSuccess {
            assets = DocumentBrandStore.list(context)
            val imported = assets.lastOrNull { it.owner == "legitimacy:$documentKey" && it.kind == "Tło kafelka" }
            if (imported != null) update(settings.copy(tileBackgroundAssetId = imported.id))
            message = "Wczytano tło kafelka. Ustawienie zapisano."
        }.onFailure { message = "Nie udało się wczytać tła kafelka: ${it.message ?: "błąd"}" }
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    assetSelectionOnly -> "Grafiki przypisane do tego dokumentu"
                    documentKey == GLOBAL_LEGITIMACY_APPEARANCE_KEY -> "Wspólny wygląd wszystkich legitymacji"
                    else -> "Indywidualny wygląd legitymacji"
                },
                fontWeight = FontWeight.Bold
            )
            if (assetSelectionOnly) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = settings.showCard, onCheckedChange = { update(settings.copy(showCard = it)) })
                    Text("Wyświetlaj tę legitymację")
                }
            }
            if (!assetSelectionOnly) {
            Text("Orientacja", fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = settings.orientation == "PIONOWA", onClick = { selectOrientation("PIONOWA") })
                Text("Pionowa")
                Spacer(Modifier.width(12.dp))
                RadioButton(selected = settings.orientation == "POZIOMA", onClick = { selectOrientation("POZIOMA") })
                Text("Pozioma")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = settings.showCard, onCheckedChange = { update(settings.copy(showCard = it)) })
                Text("Wyświetlaj całą legitymację w podglądzie")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = settings.showReverse, onCheckedChange = { update(settings.copy(showReverse = it)) })
                Text("Wyświetlaj rewers (domyślnie ukryty)")
            }
            Text(if (assetSelectionOnly) "Indywidualny kolor czcionki" else "Domyślny kolor czcionki wszystkich legitymacji", fontWeight = FontWeight.SemiBold)
            if (assetSelectionOnly) {
                FilterChip(selected = individualFontColor.isBlank(), onClick = { updateFontColor("") }, label = { Text("Kolor wspólny") })
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "#FF000000" to "Czarny", "#FF263238" to "Grafit", "#FF17365D" to "Granat",
                    "#FF174A35" to "Zieleń", "#FF7A1F2B" to "Bordo", "#FF6B4423" to "Brąz",
                    "#FF1565C0" to "Niebieski", "#FF5E35B1" to "Fiolet"
                ).forEach { (hex, label) ->
                    val selectedColor = if (assetSelectionOnly) individualFontColor else settings.fontColor
                    FilterChip(selected = selectedColor.equals(hex, true), onClick = { updateFontColor(hex) }, label = { Text(label) })
                }
            }
            Text("Kolor wspólny jest domyślnie czarny. W ustawieniach dokumentu możesz wybrać kolor indywidualny albo wrócić do koloru wspólnego.", style = MaterialTheme.typography.bodySmall)
            Text("Filtr fotografii i godła", fontWeight = FontWeight.SemiBold)
            listOf(
                "none" to "Oryginał / brak filtra",
                "grayscale" to "Czerń i biel",
                "sepia" to "Sepia"
            ).forEach { (value, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                        .clickable { update(settings.copy(imageFilter = value)) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = settings.imageFilter == value, onClick = {
                        update(settings.copy(imageFilter = value))
                    })
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("Filtr dotyczy wyłącznie fotografii posiadacza i godła / herbu. Pozostałe grafiki zachowują oryginalne kolory.",
                style = MaterialTheme.typography.bodySmall)
            Text("Elementy wzoru", fontWeight = FontWeight.SemiBold)
            listOf(
                Triple(settings.showPhoto, "Fotografia", { v: Boolean -> update(settings.copy(showPhoto = v)) }),
                Triple(settings.showLogo, "Logo wystawcy", { v: Boolean -> update(settings.copy(showLogo = v)) }),
                Triple(settings.showBackground, "Tło dokumentu", { v: Boolean -> update(settings.copy(showBackground = v)) })
            ).forEach { (checked, label, onToggle) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = checked, onCheckedChange = onToggle)
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            val animationExpanded = androidx.compose.runtime.saveable.rememberSaveable(documentKey) { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().clickable { animationExpanded.value = !animationExpanded.value }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Animacja i efekty optyczne", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(if (animationExpanded.value) "−" else "+")
            }
            if (animationExpanded.value) {
            Text("Mapa wypukłości SVG", fontWeight = FontWeight.SemiBold)
            Text(
                "Wybierz grafikę wektorową używaną jako źródło reliefu. Kształty i przezroczystość SVG zostaną zrasteryzowane do mapy wysokości. Możesz wskazać logo, godło, znak wodny albo hologram przypisany do tej legitymacji.",
                style = MaterialTheme.typography.bodySmall
            )
            GraphicAssetPreviewGrid(
                title = "Źródło mapy wypukłości",
                selectedId = settings.bumpMapAssetId,
                choices = remember(documentKey, assets) {
                    listOf(Triple("", "Automatycznie — tło dokumentu", null)) +
                        assets.filter { asset ->
                            (asset.file.endsWith(".svg", true) || asset.file.endsWith(".svg.enc", true)) ||
                                asset.mimeType.equals("image/svg+xml", true) ||
                                (asset.file.startsWith("resource:") && asset.kind in setOf(
                                    "Ikona wektorowa", "Ikona wektorowa kafelka",
                                    "Tło wektorowe", "Grafika wektorowa tła kafelków"
                                ))
                        }.distinctBy { it.id }.map { Triple(it.id, it.label, previewThumbnail(context, it.id)) }
                },
                onSelect = { selected -> update(settings.copy(bumpMapAssetId = selected, bumpMapConfigured = true)) }
            )
            Text("Siła reliefu: ${"%.2f".format(settings.bumpMapStrength)}")
            Slider(
                value = settings.bumpMapStrength,
                onValueChange = { strength -> update(settings.copy(bumpMapStrength = strength)) },
                valueRange = 0f..2.5f
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.bumpMapAssetId.isBlank(),
                    onClick = { update(settings.copy(bumpMapAssetId = "", bumpMapConfigured = true)) },
                    label = { Text("Tło") }
                )
                FilterChip(
                    selected = settings.bumpMapStrength == 1f,
                    onClick = { update(settings.copy(bumpMapStrength = 1f)) },
                    label = { Text("Domyślna siła") }
                )
                FilterChip(
                    selected = settings.bumpMapStrength == 0f,
                    onClick = { update(settings.copy(bumpMapStrength = 0f)) },
                    label = { Text("Wyłącz relief") }
                )
            }
            Text("Wielowarstwowy model optyczny", fontWeight = FontWeight.SemiBold)
            Text("Każda powierzchnia ma własną mapę wysokości, mapę normalnych wyliczaną z grafiki i siłę połysku. Efekty są dekoracyjne i nie stanowią zabezpieczeń urzędowych.", style = MaterialTheme.typography.bodySmall)
            Text("Mapa reliefu: 8-bit / 256 poziomów — automatycznie z bieżącej grafiki",
                style = MaterialTheme.typography.bodySmall)
            Text("Profil optyczny", fontWeight = FontWeight.Medium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("matte" to "Matowy", "balanced" to "Zrównoważony", "glossy" to "Błyszczący", "holographic" to "Iryzujący").forEach { (id, label) ->
                    FilterChip(selected = settings.opticalProfileId == id, onClick = { update(settings.copy(opticalProfileId = id, opticalMapsConfigured = true)) }, label = { Text(label) })
                }
            }
            Text("Jakość animacji", fontWeight = FontWeight.Medium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("auto" to "Automatyczna", "performance" to "Wydajność", "balanced" to "Średnia", "quality" to "Wysoka").forEach { (id, label) ->
                    FilterChip(selected = settings.opticalQuality == id, onClick = { update(settings.copy(opticalQuality = id, opticalMapsConfigured = true)) }, label = { Text(label) })
                }
            }
            OpticalMapEditor("Fotografia", settings.photoBumpStrength) { value ->
                update(settings.copy(photoBumpMapAssetId = "", photoBumpStrength = value, bumpMapBitDepth = 8, opticalMapsConfigured = true))
            }
            OpticalMapEditor("Godło / herb", settings.crestBumpStrength) { value ->
                update(settings.copy(crestBumpMapAssetId = "", crestBumpStrength = value, bumpMapBitDepth = 8, opticalMapsConfigured = true))
            }
            OpticalMapEditor("Logo", settings.logoBumpStrength) { value ->
                update(settings.copy(logoBumpMapAssetId = "", logoBumpStrength = value, bumpMapBitDepth = 8, opticalMapsConfigured = true))
            }
            OpticalMapEditor("Znaki wodne", settings.watermarkBumpStrength) { value ->
                update(settings.copy(watermarkBumpMapAssetId = "", watermarkBumpStrength = value, bumpMapBitDepth = 8, opticalMapsConfigured = true))
            }
            OpticalMapEditor("Hologram", settings.hologramBumpStrength) { value ->
                update(settings.copy(hologramBumpMapAssetId = "", hologramBumpStrength = value, bumpMapBitDepth = 8, opticalMapsConfigured = true))
            }
            }
            CollapsibleGraphicSettings("Elementy graficzne legitymacji") {
            Text("Elementy graficzne legitymacji", fontWeight = FontWeight.SemiBold)
            Text("Możesz dodawać dowolną liczbę niezależnych elementów. Każdy może mieć własną grafikę, kolor, położenie, skalę, obrót i opcjonalny podpis.", style = MaterialTheme.typography.bodySmall)
            val editableGraphics = defaultCredentialGraphicElements(settings)
            editableGraphics.forEachIndexed { index, element ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(when (element.id) {
                                "graphic-1" -> "Flaga"
                                "graphic-2" -> "Godło / herb"
                                else -> "Element ${index + 1}"
                            }, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = {
                                if (index > 0) update(settings.copy(graphicElements = editableGraphics.toMutableList().apply {
                                    add(index - 1, removeAt(index))
                                }))
                            }, enabled = index > 0) { Text("↑") }
                            TextButton(onClick = {
                                if (index < editableGraphics.lastIndex) update(settings.copy(graphicElements = editableGraphics.toMutableList().apply {
                                    add(index + 1, removeAt(index))
                                }))
                            }, enabled = index < editableGraphics.lastIndex) { Text("↓") }
                            TextButton(onClick = {
                                expandedGraphicId = if (expandedGraphicId == element.id) null else element.id
                            }) { Text(if (expandedGraphicId == element.id) "Zwiń" else "Edytuj") }
                            Checkbox(checked = element.visible, onCheckedChange = { checked ->
                                update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(visible = checked) else it }))
                            })
                            Text("Wyświetl")
                            TextButton(onClick = { update(settings.copy(graphicElements = editableGraphics.filterNot { it.id == element.id })) }) { Text("Usuń") }
                        }
                        if (expandedGraphicId == element.id) {
                        GraphicAssetPreviewGrid(
                            title = "Grafika — dowolny zasób", selectedId = element.assetId,
                            choices = remember(documentKey, assets) {
                                listOf(Triple("", "Bez grafiki", null)) + assets.filter { it.kind in setOf(
                                    "Herb", "Godło", "Logo", "Flaga", "Symbol", "Pieczęć", "Wzór podpisu odręcznego",
                                    "Pozostałe", "Fotografia", "Znak wodny", "Ikona", "Ikona wektorowa", "Ikona wektorowa kafelka",
                                    "Tło wektorowe", "Tło graficzne", "Grafika wektorowa tła kafelków",
                                    "Animowany hologram", "Tło dokumentu", "Tło kafelka")
                                }.distinctBy { it.id }.map { Triple(it.id, it.label, previewThumbnail(context, it.id)) }
                            },
                            onSelect = { selected -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(assetId = selected) else it })) }
                        )
                        OutlinedButton(onClick = { selectedGraphicSlot = element.id; genericGraphicPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml")) },
                            modifier = Modifier.fillMaxWidth()) { Text("Wczytaj dowolną grafikę lub SVG") }
                        OutlinedTextField(value = element.caption,
                            onValueChange = { caption -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(caption = caption) else it })) },
                            label = { Text("Podpis — opcjonalny") }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 3)
                        Text("Rozmiar grafiki: ${"%.2f".format(element.scale)}")
                        Slider(element.scale, { scale -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(scale = scale) else it })) }, valueRange = 0.25f..6f)
                        Text("Kolor grafiki i podpisu")
                        OutlinedTextField(
                            value = element.tintColor,
                            onValueChange = { color ->
                                update(settings.copy(graphicElements = editableGraphics.map {
                                    if (it.id == element.id) it.copy(tintColor = color.take(9).uppercase()) else it
                                }))
                            },
                            label = { Text("Kolor HEX — puste pole zachowuje oryginał") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("" to "Oryginalny", "#FF000000" to "Czarny", "#FF17365D" to "Granat",
                                "#FFB5122B" to "Czerwony", "#FF167A50" to "Zielony", "#FFB8860B" to "Złoty").forEach { (color, label) ->
                                FilterChip(selected = element.tintColor == color,
                                    onClick = { update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(tintColor = color) else it })) },
                                    label = { Text(label) })
                            }
                        }
                        Text("Przesunięcie poziome: ${element.x.toInt()} dp")
                        Slider(element.x, { x -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(x = x) else it })) }, valueRange = -180f..360f)
                        Text("Przesunięcie pionowe: ${element.y.toInt()} dp")
                        Slider(element.y, { y -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(y = y) else it })) }, valueRange = -180f..240f)
                        Text("Obrót: ${element.rotation.toInt()}°")
                        Slider(element.rotation, { rotation -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(rotation = rotation) else it })) }, valueRange = -180f..180f)
                        val elementAnimationExpanded = androidx.compose.runtime.saveable.rememberSaveable(element.id) { mutableStateOf(false) }
                        Row(Modifier.fillMaxWidth().clickable { elementAnimationExpanded.value = !elementAnimationExpanded.value }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Animacja elementu", modifier = Modifier.weight(1f))
                            Text(if (elementAnimationExpanded.value) "−" else "+")
                        }
                        if (elementAnimationExpanded.value) {
                        Text("Wysokość Z: ${(element.depthZ * 100).toInt()}%")
                        Slider(element.depthZ, { depth -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(depthZ = depth) else it })) }, valueRange = 0f..1f)
                        Text("Intensywność reliefu: ${(element.reliefGain * 100).toInt()}%")
                        Slider(element.reliefGain, { gain -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(reliefGain = gain) else it })) }, valueRange = 0f..2f)
                        Text("Szerokość reliefu ramki: ${element.borderWidth.toInt()}")
                        Slider(element.borderWidth, { width -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(borderWidth = width) else it })) }, valueRange = 0f..8f)
                        Text("Wysokość reliefu ramki: ${(element.borderHeight * 100).toInt()}%")
                        Slider(element.borderHeight, { height -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(borderHeight = height) else it })) }, valueRange = 0f..1f)
                        Text("Zaokrąglenie reliefu ramki: ${element.borderRadius.toInt()}")
                        Slider(element.borderRadius, { radius -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(borderRadius = radius) else it })) }, valueRange = 0f..12f)
                        }
                        if (element.caption.isNotBlank()) {
                            Text("Rozmiar podpisu: ${"%.2f".format(element.captionScale)}")
                            Slider(element.captionScale, { scale -> update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(captionScale = scale) else it })) }, valueRange = 0.5f..4f)
                            SimpleGraphicCaptionPosition(element.captionPosition) { position ->
                                update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(captionPosition = position) else it }))
                            }
                            Text("Justowanie podpisu")
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Lewo", "Środek", "Prawo").forEach { alignment ->
                                    FilterChip(selected = element.captionAlignment == alignment,
                                        onClick = { update(settings.copy(graphicElements = editableGraphics.map { if (it.id == element.id) it.copy(captionAlignment = alignment) else it })) },
                                        label = { Text(alignment) })
                                }
                            }
                        }
                        }
                    }
                }
            }
            OutlinedButton(onClick = {
                val id = "graphic-${java.util.UUID.randomUUID()}"
                update(settings.copy(graphicElements = editableGraphics + CredentialGraphicElement(id = id)))
            }, modifier = Modifier.fillMaxWidth()) { Text("Dodaj element graficzny (${editableGraphics.size + 1})") }
            }
            Text("Widoczność pól ustawiasz bezpośrednio przy odpowiednim polu danych.", style = MaterialTheme.typography.bodySmall)
            }
            if (true) {
            Text(
                if (documentKey == GLOBAL_LEGITIMACY_APPEARANCE_KEY) "Wybierz wspólne zasoby graficzne dla wszystkich legitymacji."
                else "Wybierz zasoby graficzne przypisane do tego dokumentu.",
                style = MaterialTheme.typography.bodySmall
            )
            CollapsibleGraphicSettings("Godło / herb — ustawienia zasobu") {
            GraphicAssetPreviewGrid(
                title = "Herb / godło — wybierz podgląd",
                selectedId = settings.crestAssetId,
                choices = remember(documentKey, assets) {
                    listOf(Triple("", "Brak herbu", null)) + assets.filter { it.kind == "Herb" || it.kind == "Godło" }
                        .map { Triple(it.id, it.label, previewThumbnail(context, it.id)) }
                },
                onSelect = { update(settings.copy(crestAssetId = it)) }
            )
            OutlinedButton(onClick = { crestPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml")) }, modifier = Modifier.fillMaxWidth()) {
                Text("Wczytaj własny herb")
            }
            Text("Dwuwierszowy napis obok godła / herbu", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = settings.crestCaption,
                onValueChange = { update(settings.copy(crestCaption = it)) },
                label = { Text("Napis, np. Rzeczpospolita\nPolska") },
                placeholder = { Text("Rzeczpospolita\nPolska") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 2
            )
            Box {
                OutlinedButton(onClick = { positionMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Położenie napisu: ${settings.captionPosition}")
                }
                DropdownMenu(expanded = positionMenu, onDismissRequest = { positionMenu = false }) {
                    listOf("Nad herbem", "Pod herbem", "Po lewej", "Po prawej").forEach { position ->
                        DropdownMenuItem(text = { Text(position) }, onClick = {
                            update(settings.copy(captionPosition = position)); positionMenu = false
                        })
                    }
                }
            }
            }
            CollapsibleGraphicSettings("Flaga — ustawienia zasobu") {
            GraphicAssetPreviewGrid(
                title = "Flaga — wybierz podgląd",
                selectedId = settings.flagAssetId,
                choices = remember(documentKey, assets) {
                    listOf(Triple("", "Brak własnej flagi", null)) + assets.filter { it.kind == "Flaga" }
                        .map { Triple(it.id, it.label, previewThumbnail(context, it.id)) }
                },
                onSelect = { update(settings.copy(flagAssetId = it)) }
            )
            OutlinedButton(onClick = { flagPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml")) }, modifier = Modifier.fillMaxWidth()) {
                Text("Wczytaj własną flagę")
            }
            }
            CollapsibleGraphicSettings("Logo — ustawienia zasobu") {
            GraphicAssetPreviewGrid(
                title = "Logo wystawcy — wybierz podgląd",
                selectedId = settings.logoAssetId,
                choices = remember(documentKey, assets) {
                    listOf(Triple("", "Brak własnego logo", null)) + assets.filter { it.kind == "Logo" }
                        .map { Triple(it.id, it.label, previewThumbnail(context, it.id)) }
                },
                onSelect = { update(settings.copy(logoAssetId = it)) }
            )
            OutlinedButton(onClick = { logoPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml")) }, modifier = Modifier.fillMaxWidth()) {
                Text("Wczytaj własne logo")
            }
            }
            val backgroundChoices = remember(documentKey, assets) { listOf(Triple("", "Domyślne tło", null)) +
                builtInCredentialBackgrounds.map { (resourceName, label) ->
                    val id = BUILTIN_BACKGROUND_PREFIX + resourceName
                    Triple(id, label, previewThumbnail(context, id))
                } + assets.filter { it.kind == "Tło dokumentu" }
                    .map { Triple(it.id, it.label, previewThumbnail(context, it.id)) }
            }
            Text("Tło legitymacji", fontWeight = FontWeight.SemiBold)
            Text("Wybierz tło z katalogu", style = MaterialTheme.typography.bodySmall)
            GraphicAssetPreviewGrid(
                title = "Tło legitymacji — wybierz podgląd",
                selectedId = settings.backgroundAssetId,
                choices = backgroundChoices,
                onSelect = { update(settings.copy(backgroundAssetId = it)) }
            )
            OutlinedButton(onClick = { backgroundPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml")) }, modifier = Modifier.fillMaxWidth()) {
                Text("Wczytaj własne tło")
            }
            GraphicAssetPreviewGrid(
                title = "Tło kafelka dokumentu — wybierz podgląd",
                selectedId = settings.tileBackgroundAssetId,
                choices = remember(documentKey, assets) { listOf(Triple("", "Domyślne tło kafelka", null)) +
                    builtInCredentialBackgrounds.map { (resourceName, label) ->
                        val id = BUILTIN_BACKGROUND_PREFIX + resourceName
                        Triple(id, label, previewThumbnail(context, id))
                    } + assets.filter { it.kind == "Tło kafelka" || it.kind == "Tło dokumentu" }
                        .map { Triple(it.id, it.label, previewThumbnail(context, it.id)) } },
                onSelect = { update(settings.copy(tileBackgroundAssetId = it)) }
            )
            OutlinedButton(onClick = { tileBackgroundPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml")) },
                modifier = Modifier.fillMaxWidth()) { Text("Wczytaj własne tło kafelka") }

            val isGlobalDocumentAppearance = documentKey == GLOBAL_LEGITIMACY_APPEARANCE_KEY
            val selectedDocumentTileVectorBackground = if (isGlobalDocumentAppearance) {
                settings.tileVectorBackgroundAssetId
            } else {
                context.getSharedPreferences("legitimacy_preview_preferences", Context.MODE_PRIVATE)
                    .getString("${documentKey}_tile_vector_background", "").orEmpty()
            }
            Text("Wektorowe tło kafelka dokumentu — wybierz podgląd", fontWeight = FontWeight.SemiBold)
            GraphicAssetPreviewGrid(
                title = if (isGlobalDocumentAppearance)
                    "Wspólne wektorowe tło kafelków wszystkich dokumentów"
                else "Wektorowe tło kafelka tego dokumentu",
                selectedId = selectedDocumentTileVectorBackground,
                choices = remember(documentKey, assets) {
                    listOf(Triple("", if (isGlobalDocumentAppearance) "Domyślne wspólne tło" else "Użyj wspólnego tła dokumentów", null)) +
                        assets.filter { it.kind == "Grafika wektorowa tła kafelków" }
                            .map { Triple(it.id, it.label, previewThumbnail(context, it.id)) }
                },
                onSelect = { update(settings.copy(tileVectorBackgroundAssetId = it)) }
            )
            Text(
                if (isGlobalDocumentAppearance)
                    "Wspólne tło jest używane przez wszystkie dokumenty w Główne → Dokumenty, zarówno pogrupowane, jak i niepogrupowane. Dokument może otrzymać własne tło w jego ustawieniach."
                else
                    "Wybór grafiki zastępuje wspólne tło wyłącznie dla tego dokumentu. Opcja „Użyj wspólnego tła dokumentów” przywraca dziedziczenie ustawienia globalnego.",
                style = MaterialTheme.typography.bodySmall
            )
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tileVectorMotifOptions.forEach { (id, label) ->
                    FilterChip(selected = settings.tileVectorMotifId == id, onClick = { update(settings.copy(tileVectorMotifId = id)) }, label = { Text(label) })
                }
            }
            Text("Miniikona kafelka", fontWeight = FontWeight.SemiBold)
            val iconChoices = remember(context) {
                listOf("" to "Automatyczna") + tileIconChoices.filter {
                    context.resources.getIdentifier(it.first, "drawable", context.packageName) != 0
                }
            }
            iconChoices.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { (id, label) ->
                        val resourceId = if (id.isBlank()) 0 else context.resources.getIdentifier(id, "drawable", context.packageName)
                        Card(Modifier.weight(1f).clickable { update(settings.copy(tileIconAssetId = id)) },
                            border = androidx.compose.foundation.BorderStroke(if (settings.tileIconAssetId == id) 2.dp else 1.dp,
                                if (settings.tileIconAssetId == id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                            Column(Modifier.fillMaxWidth().padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (resourceId != 0) Image(painterResource(resourceId), contentDescription = label,
                                    modifier = Modifier.size(30.dp), contentScale = ContentScale.Fit)
                                else Icon(Icons.Filled.MoreVert, contentDescription = label, modifier = Modifier.size(30.dp))
                                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2)
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text("Animowany hologram", fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = settings.showHologram, onCheckedChange = { update(settings.copy(showHologram = it)) })
                Text("Wyświetlaj animowany hologram na legitymacji")
            }
            GraphicAssetPreviewGrid(
                title = "Wybór hologramu z zasobów — podgląd",
                selectedId = settings.hologramAssetId,
                choices = remember(documentKey, assets) {
                    assets.filter { it.kind == "Animowany hologram" }
                        .map { Triple(it.id, it.label, previewThumbnail(context, it.id)) }
                },
                onSelect = { update(settings.copy(hologramAssetId = it)) }
            )
            Text("Przezroczystość hologramu: ${(settings.hologramAlpha * 100).toInt()}%")
            Slider(settings.hologramAlpha, { update(settings.copy(hologramAlpha = it)) }, valueRange = 0f..1f)
            Text("Rozmiar hologramu: ${"%.2f".format(settings.hologramScale)}")
            Slider(settings.hologramScale, { update(settings.copy(hologramScale = it)) }, valueRange = 0.45f..1.8f)
            Text("Położenie poziome hologramu: ${settings.hologramOffsetX.toInt()} dp")
            Slider(settings.hologramOffsetX, { update(settings.copy(hologramOffsetX = it)) }, valueRange = -120f..120f)
            Text("Położenie pionowe hologramu: ${settings.hologramOffsetY.toInt()} dp")
            Slider(settings.hologramOffsetY, { update(settings.copy(hologramOffsetY = it)) }, valueRange = -120f..120f)
            Text("Kolor gradientowego tła kafelka — paleta heraldyczna", fontWeight = FontWeight.SemiBold)
            tileGradientPaletteOptions.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { palette ->
                        FilterChip(selected = settings.tileGradientPaletteId == palette.id,
                            onClick = { update(settings.copy(tileGradientPaletteId = palette.id)) },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    palette.colors.forEach { hex ->
                                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(50))
                                            .background(Color(android.graphics.Color.parseColor(hex))))
                                    }
                                    Text(palette.label, style = MaterialTheme.typography.labelSmall)
                                }
                            })
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (!assetSelectionOnly) {
            Text("Typografia etykiet", fontWeight = FontWeight.SemiBold)
            Text("Skala etykiet: ${"%.2f".format(settings.labelScale)}")
            Slider(settings.labelScale, { update(settings.copy(labelScale = it)) }, valueRange = 0.6f..2f)
            Text("Obrót etykiet: ${settings.labelRotation.toInt()}°")
            Slider(settings.labelRotation, { update(settings.copy(labelRotation = it)) }, valueRange = -180f..180f)
            Text("Przesunięcie etykiet X: ${settings.labelOffsetX.toInt()} dp")
            Slider(settings.labelOffsetX, { update(settings.copy(labelOffsetX = it)) }, valueRange = -40f..40f)
            Text("Przesunięcie etykiet Y: ${settings.labelOffsetY.toInt()} dp")
            Slider(settings.labelOffsetY, { update(settings.copy(labelOffsetY = it)) }, valueRange = -40f..40f)
            Text("Typografia danych", fontWeight = FontWeight.SemiBold)
            Text("Skala danych: ${"%.2f".format(settings.valueScale)}")
            Slider(settings.valueScale, { update(settings.copy(valueScale = it)) }, valueRange = 0.6f..2f)
            Text("Obrót danych: ${settings.valueRotation.toInt()}°")
            Slider(settings.valueRotation, { update(settings.copy(valueRotation = it)) }, valueRange = -180f..180f)
            Text("Przesunięcie danych X: ${settings.valueOffsetX.toInt()} dp")
            Slider(settings.valueOffsetX, { update(settings.copy(valueOffsetX = it)) }, valueRange = -40f..40f)
            Text("Przesunięcie danych Y: ${settings.valueOffsetY.toInt()} dp")
            Slider(settings.valueOffsetY, { update(settings.copy(valueOffsetY = it)) }, valueRange = -40f..40f)
            var fontMenu by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { fontMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Krój pisma: " + when (settings.fontFamily) {
                        "serif" -> "Szeryfowy"
                        "mono" -> "Monospace"
                        "cursive" -> "Ozdobny"
                        else -> "Bezszeryfowy"
                    })
                }
                DropdownMenu(expanded = fontMenu, onDismissRequest = { fontMenu = false }) {
                    listOf("sans" to "Bezszeryfowy (systemowy)", "serif" to "Szeryfowy (systemowy)",
                        "mono" to "Monospace (systemowy)", "cursive" to "Ozdobny (systemowy)").forEach { (id, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            update(settings.copy(fontFamily = id)); fontMenu = false
                        })
                    }
                }
            }
            OutlinedButton(onClick = {
                update(settings.copy(graphicElements = defaultCredentialGraphicElements(settings).mapIndexed { index, element -> element.copy(x = if (index == 1) 76f else 0f, y = 0f, scale = 1f, rotation = 0f, captionScale = 1f) }, graphicScale = 1f, graphicRotation = 0f, graphicOffsetX = 0f,
                    graphicOffsetY = 0f, crestScale = 1f, crestRotation = 0f, crestOffsetX = 0f,
                    crestOffsetY = 0f, flagScale = 1f, flagRotation = 0f, flagOffsetX = 0f,
                    flagOffsetY = 0f, labelScale = 1f, labelRotation = 0f, labelOffsetX = 0f,
                    labelOffsetY = 0f, valueScale = 1f, valueRotation = 0f, valueOffsetX = 0f,
                    valueOffsetY = 0f, fontFamily = "sans"))
            }, modifier = Modifier.fillMaxWidth()) { Text("Przywróć domyślne przekształcenia") }
            if (showCredentialPreview) {
                CredentialTemplatePreview(documentKey, settings, assetRevision)
                Text("Wspólny schemat edycji zachowuje indywidualne zasoby i dane wybranego dokumentu.", style = MaterialTheme.typography.labelSmall)
            }
            } else {
                Text("Przypisanie grafiki dotyczy wyłącznie tego dokumentu i nie zmienia pozostałych legitymacji.", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SimpleGraphicCaptionPosition(value: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("Położenie podpisu: $value") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf("Po prawej", "Po lewej", "Nad grafiką", "Pod grafiką").forEach { position ->
                DropdownMenuItem(text = { Text(position) }, onClick = { onSelect(position); expanded = false })
            }
        }
    }
}

@Composable
internal fun LegitimacyHeraldry(
    settings: LegitimacyPreviewSettings,
    documentKey: String,
    vertical: Boolean = false,
    assetRevision: Int = 0,
    title: String = "DOKUMENT",
    subtitle: String = "",
    opticalLight: FloatArray? = null,
    opticalPitch: Float = 0f,
    opticalRoll: Float = 0f
) {
    val context = LocalContext.current
    val assignedCrest = remember(documentKey, assetRevision, title) {
        DocumentBrandStore.imageForDocument(context, documentKey, title, "Herb")
            ?: DocumentBrandStore.imageForDocument(context, documentKey, title, "Godło")
            ?: defaultDocumentEmblem(context, title)
    }
    val assignedFlag = remember(documentKey, assetRevision, title) {
        DocumentBrandStore.imageForDocument(context, documentKey, title, "Flaga") ?: defaultDocumentFlag(context, title)
    }
    val elements = remember(settings.graphicElements, settings.crestAssetId, settings.flagAssetId, settings.crestCaption,
        settings.showFlag, settings.showCrest, settings.flagScale, settings.crestScale, settings.flagOffsetX, settings.flagOffsetY,
        settings.crestOffsetX, settings.crestOffsetY, settings.flagRotation, settings.crestRotation) {
        defaultCredentialGraphicElements(settings)
    }
    val imageFilter = remember(settings.imageFilter) { credentialImageColorFilter(settings.imageFilter) }
    val geometryFactor = if (vertical) 1f else 0.55f
    val heraldryHeight = elements.filter { it.visible }.maxOfOrNull { element ->
        (element.y + 46f * element.scale + if (element.caption.isBlank()) 0f else 22f * element.captionScale) * geometryFactor
    }?.coerceIn(132f, 380f) ?: 132f
    Box(Modifier.fillMaxWidth().height(if (vertical) heraldryHeight.dp else heraldryHeight.coerceAtMost(220f).dp)) {
        elements.forEachIndexed { index, element ->
            if (element.visible) {
                val fallback = when (element.id) { "graphic-1" -> assignedFlag; "graphic-2" -> assignedCrest; else -> null }
                val bitmap = remember(element.assetId, fallback, assetRevision) {
                    element.assetId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) } ?: fallback
                }
                val localLight = opticalLight?.let { light ->
                    val angle = element.rotation * kotlin.math.PI / 180.0
                    val c = kotlin.math.cos(angle).toFloat()
                    val sn = kotlin.math.sin(angle).toFloat()
                    floatArrayOf(c * light[0] + sn * light[1], -sn * light[0] + c * light[1], light[2])
                }
                Row(
                    modifier = Modifier.offset(x = (element.x * geometryFactor).dp, y = (element.y * geometryFactor).dp).graphicsLayer {
                        rotationZ = element.rotation
                        if (opticalLight != null) {
                            translationX = opticalRoll * element.depthZ * density * 0.35f
                            translationY = -opticalPitch * element.depthZ * density * 0.35f
                        }
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (element.captionPosition == "Po lewej" && element.caption.isNotBlank()) {
                        Text(element.caption, fontSize = (10f * element.captionScale * geometryFactor).sp,
                            lineHeight = (12f * element.captionScale * geometryFactor).sp, fontWeight = FontWeight.SemiBold,
                            textAlign = credentialCaptionTextAlign(element.captionAlignment),
                            color = credentialFontColor(element.tintColor.ifBlank { settings.fontColor }))
                    }
                    if (element.captionPosition == "Nad grafiką" || element.captionPosition == "Pod grafiką") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (element.captionPosition == "Nad grafiką" && element.caption.isNotBlank()) {
                                Text(element.caption, modifier = Modifier.fillMaxWidth(), fontSize = (10f * element.captionScale * geometryFactor).sp,
                                    lineHeight = (12f * element.captionScale * geometryFactor).sp, fontWeight = FontWeight.SemiBold,
                                    textAlign = credentialCaptionTextAlign(element.captionAlignment),
                                    color = credentialFontColor(element.tintColor.ifBlank { settings.fontColor }))
                            }
                            if (bitmap != null) {
                            val graphicSize = (46f * element.scale * geometryFactor).dp
                            val aspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
                            Box(Modifier.size(
                                width = graphicSize * aspect.coerceAtMost(1f),
                                height = graphicSize / aspect.coerceAtLeast(1f)
                            )) {
                                // Cień o rzeczywistym konturze bitmapy powstaje wewnątrz
                                // płaszczyzny konkretnej flagi, herbu lub własnej grafiki.
                                if (localLight != null && element.depthZ > 0.1f) {
                                    CredentialCastShadowLayer(
                                        worldLight = localLight, pitch = opticalPitch, roll = opticalRoll,
                                        depth = element.depthZ, receiverDepth = 0.1f,
                                        centerX = 0.5f, centerY = 0.5f,
                                        widthFraction = 1f, heightFraction = 1f,
                                        silhouette = bitmap
                                    )
                                }
                                Image(bitmap.asImageBitmap(), contentDescription = "Element graficzny legitymacji ${index + 1}",
                                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds,
                                    colorFilter = element.tintColor.takeIf { it.isNotBlank() }?.let { ColorFilter.tint(credentialFontColor(it)) }
                                        ?: if (element.id == "graphic-2") imageFilter else null)
                                if (localLight != null && settings.crestBumpStrength * element.reliefGain > 0f) {
                                    CredentialBumpMapLayer(worldLight = localLight, bitmap = bitmap,
                                        strength = settings.crestBumpStrength * element.reliefGain, pitch = opticalPitch, roll = opticalRoll,
                                        profile = settings.opticalProfileId, bitDepth = 8, raylight = false,
                                        borderWidth = element.borderWidth, borderHeight = element.borderHeight, borderRadius = element.borderRadius,
                                        modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                            if (element.captionPosition == "Pod grafiką" && element.caption.isNotBlank()) {
                                Text(element.caption, modifier = Modifier.fillMaxWidth(), fontSize = (10f * element.captionScale * geometryFactor).sp,
                                    lineHeight = (12f * element.captionScale * geometryFactor).sp, fontWeight = FontWeight.SemiBold,
                                    textAlign = credentialCaptionTextAlign(element.captionAlignment),
                                    color = credentialFontColor(element.tintColor.ifBlank { settings.fontColor }))
                            }
                        }
                    } else {
                        if (bitmap != null) {
                            val graphicSize = (46f * element.scale * geometryFactor).dp
                            val aspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
                            Box(Modifier.size(
                                width = graphicSize * aspect.coerceAtMost(1f),
                                height = graphicSize / aspect.coerceAtLeast(1f)
                            )) {
                                // Cień o rzeczywistym konturze bitmapy powstaje wewnątrz
                                // płaszczyzny konkretnej flagi, herbu lub własnej grafiki.
                                if (localLight != null && element.depthZ > 0.1f) {
                                    CredentialCastShadowLayer(
                                        worldLight = localLight, pitch = opticalPitch, roll = opticalRoll,
                                        depth = element.depthZ, receiverDepth = 0.1f,
                                        centerX = 0.5f, centerY = 0.5f,
                                        widthFraction = 1f, heightFraction = 1f,
                                        silhouette = bitmap
                                    )
                                }
                                Image(bitmap.asImageBitmap(), contentDescription = "Element graficzny legitymacji ${index + 1}",
                                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds,
                                    colorFilter = element.tintColor.takeIf { it.isNotBlank() }?.let { ColorFilter.tint(credentialFontColor(it)) }
                                        ?: if (element.id == "graphic-2") imageFilter else null)
                                if (localLight != null && settings.crestBumpStrength * element.reliefGain > 0f) {
                                    CredentialBumpMapLayer(worldLight = localLight, bitmap = bitmap,
                                        strength = settings.crestBumpStrength * element.reliefGain, pitch = opticalPitch, roll = opticalRoll,
                                        profile = settings.opticalProfileId, bitDepth = 8, raylight = false,
                                        borderWidth = element.borderWidth, borderHeight = element.borderHeight, borderRadius = element.borderRadius,
                                        modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                        if (element.captionPosition != "Po lewej" && element.caption.isNotBlank()) {
                            Text(element.caption, fontSize = (10f * element.captionScale * geometryFactor).sp,
                                lineHeight = (12f * element.captionScale * geometryFactor).sp, fontWeight = FontWeight.SemiBold,
                                textAlign = credentialCaptionTextAlign(element.captionAlignment),
                                color = credentialFontColor(element.tintColor.ifBlank { settings.fontColor }))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CredentialFieldValue(
    item: Triple<String, String, String>,
    labelFontSize: androidx.compose.ui.unit.TextUnit,
    valueFontSize: androidx.compose.ui.unit.TextUnit,
    settings: LegitimacyPreviewSettings
) {
    val family = when (settings.fontFamily) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        "cursive" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }
    val reservedGap = (
        4f +
            kotlin.math.abs(settings.valueOffsetY - settings.labelOffsetY) +
            (valueFontSize.value * (settings.valueScale - 1f).coerceAtLeast(0f)) +
            (labelFontSize.value * (settings.labelScale - 1f).coerceAtLeast(0f))
        ).coerceIn(4f, 96f).dp
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(reservedGap)) {
        Text(item.third.ifBlank { "—" }, modifier = Modifier.fillMaxWidth().graphicsLayer {
                rotationZ = settings.valueRotation
                translationX = settings.valueOffsetX * density
                translationY = settings.valueOffsetY * density
            },
            fontSize = valueFontSize * settings.valueScale,
            lineHeight = valueFontSize * settings.valueScale * 1.2f,
            fontFamily = family,
            color = if (settings.fontColor.isBlank()) MaterialTheme.colorScheme.onSurface else credentialFontColor(settings.fontColor),
            fontWeight = FontWeight.SemiBold, maxLines = 2, softWrap = true,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(item.second, modifier = Modifier.fillMaxWidth().graphicsLayer {
                rotationZ = settings.labelRotation
                translationX = settings.labelOffsetX * density
                translationY = settings.labelOffsetY * density
            },
            fontSize = labelFontSize * settings.labelScale,
            lineHeight = labelFontSize * settings.labelScale * 1.2f,
            fontFamily = family,
            color = if (settings.fontColor.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else credentialFontColor(settings.fontColor),
            fontWeight = FontWeight.Medium, maxLines = 2, softWrap = true,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

private fun credentialCaptionTextAlign(value: String): androidx.compose.ui.text.style.TextAlign = when (value) {
    "Lewo" -> androidx.compose.ui.text.style.TextAlign.Start
    "Prawo" -> androidx.compose.ui.text.style.TextAlign.End
    else -> androidx.compose.ui.text.style.TextAlign.Center
}

private fun credentialFontColor(value: String): Color = runCatching {
    Color(android.graphics.Color.parseColor(value.ifBlank { "#FF000000" }))
}.getOrDefault(Color.Black)

private fun credentialImageColorFilter(mode: String): ColorFilter? {
    val matrix = when (mode) {
        "grayscale" -> ColorMatrix().apply { setToSaturation(0f) }
        "sepia" -> ColorMatrix(floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        ))
        else -> return null
    }
    return ColorFilter.colorMatrix(matrix)
}

@Composable
internal fun UnifiedCredentialCard(
    documentKey: String,
    title: String,
    subtitle: String,
    holderName: String,
    fields: List<Triple<String, String, String>>,
    settings: LegitimacyPreviewSettings,
    photo: Bitmap? = null,
    fallbackBackgroundRes: Int = R.drawable.tlo_legitymacji_szare,
    assetRevision: Int = 0,
    validity: Boolean? = null
) {
    val context = LocalContext.current
    var showQr by remember(documentKey) { mutableStateOf(false) }
    var showInfo by remember(documentKey) { mutableStateOf(false) }
    var showIdentityDetails by remember(documentKey) { mutableStateOf(false) }
    var showShortcuts by remember(documentKey) { mutableStateOf(false) }
    var animationEnabled by remember(documentKey) { mutableStateOf(false) }
    var sensorPitch by remember(documentKey) { mutableFloatStateOf(0f) }
    var sensorRoll by remember(documentKey) { mutableFloatStateOf(0f) }
    var worldLight by remember(documentKey) { mutableStateOf(floatArrayOf(0f, -0.5f, 0.8660254f)) }
    val rotationVectorSensor = remember(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? android.hardware.SensorManager
        // Preferowany jest pełny wektor orientacji (9 DOF); na urządzeniach bez
        // magnetometru używamy wektora obrotu bez odniesienia magnetycznego.
        manager?.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR)
            ?: manager?.getDefaultSensor(android.hardware.Sensor.TYPE_GAME_ROTATION_VECTOR)
    }
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as? android.hardware.SensorManager
    }
    DisposableEffect(animationEnabled, rotationVectorSensor, sensorManager) {
        if (animationEnabled && rotationVectorSensor != null && sensorManager != null) {
            val rotationMatrix = FloatArray(9)
            val displayMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            val listener = object : android.hardware.SensorEventListener {
                override fun onSensorChanged(event: android.hardware.SensorEvent) {
                    if (event.sensor.type != rotationVectorSensor.type || event.values.size < 3 || event.values.any { !it.isFinite() }) return
                    android.hardware.SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    val rotation = (context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager)?.defaultDisplay?.rotation ?: android.view.Surface.ROTATION_0
                    val (axisX, axisY) = when (rotation) {
                        android.view.Surface.ROTATION_90 -> android.hardware.SensorManager.AXIS_Y to android.hardware.SensorManager.AXIS_MINUS_X
                        android.view.Surface.ROTATION_180 -> android.hardware.SensorManager.AXIS_MINUS_X to android.hardware.SensorManager.AXIS_MINUS_Y
                        android.view.Surface.ROTATION_270 -> android.hardware.SensorManager.AXIS_MINUS_Y to android.hardware.SensorManager.AXIS_X
                        else -> android.hardware.SensorManager.AXIS_X to android.hardware.SensorManager.AXIS_Y
                    }
                    if (!android.hardware.SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, displayMatrix)) return
                    android.hardware.SensorManager.getOrientation(displayMatrix, orientation)
                    // Fixed north/up light, transformed into the current display coordinate system.
                    worldLight = floatArrayOf(
                        displayMatrix[3] * 0.5f + displayMatrix[6] * 0.8660254f,
                        -(displayMatrix[4] * 0.5f + displayMatrix[7] * 0.8660254f),
                        displayMatrix[5] * 0.5f + displayMatrix[8] * 0.8660254f
                    )
                    // Azimuth affects lighting, not the two-axis card parallax.
                    val nextPitch = Math.toDegrees(orientation[1].toDouble()).toFloat().coerceIn(-24f, 24f)
                    val nextRoll = Math.toDegrees(orientation[2].toDouble()).toFloat().coerceIn(-24f, 24f)
                    sensorPitch = sensorPitch * 0.78f + nextPitch * 0.22f
                    sensorRoll = sensorRoll * 0.78f + nextRoll * 0.22f
                }
                override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(
                listener,
                rotationVectorSensor,
                android.hardware.SensorManager.SENSOR_DELAY_GAME
            )
            onDispose {
                sensorManager.unregisterListener(listener)
                worldLight = floatArrayOf(0f, -0.5f, 0.8660254f)
                sensorPitch = 0f
                sensorRoll = 0f
            }
        } else {
            sensorPitch = 0f
            sensorRoll = 0f
            onDispose { }
        }
    }
    val animationRotation by animateFloatAsState(
        targetValue = if (animationEnabled) 7f else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "credential-card-animation"
    )
    val imageFilter = remember(settings.imageFilter) { credentialImageColorFilter(settings.imageFilter) }
    val horizontal = settings.orientation == "POZIOMA"
    val cardShape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    val background = remember(settings.backgroundAssetId, documentKey, assetRevision, title, fallbackBackgroundRes) {
        settings.backgroundAssetId.takeIf { it.isNotBlank() }?.let { selected ->
            credentialBackgroundResourceId(context, selected)?.let { BitmapFactory.decodeResource(context.resources, it) }
                ?: DocumentBrandStore.preview(context, selected)
        }
            ?: DocumentBrandStore.imageForDocument(context, documentKey, title, "Tło dokumentu")
            ?: if (fallbackBackgroundRes != R.drawable.tlo_legitymacji_szare) {
                BitmapFactory.decodeResource(context.resources, fallbackBackgroundRes)
            } else {
                defaultDocumentBackground(context, title)
                    ?: BitmapFactory.decodeResource(context.resources, fallbackBackgroundRes)
            }
    }
    val bumpMapBitmap = remember(settings.bumpMapAssetId, background, assetRevision) {
        credentialBumpMapBitmap(context, settings.bumpMapAssetId, background)
    }
    // Jeżeli użytkownik nie wskazał osobnego pliku mapy, relief jest tworzony
    // bezpośrednio z aktualnej grafiki danej warstwy — bez dodatkowych plików źródłowych.
    val crestSourceBitmap = remember(settings.crestAssetId, documentKey, title, assetRevision) {
        settings.crestAssetId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) }
            ?: DocumentBrandStore.imageForDocument(context, documentKey, title, "Herb")
            ?: defaultDocumentEmblem(context, title)
    }
    val hologramSourceBitmap = remember(settings.hologramAssetId, assetRevision) {
        settings.hologramAssetId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) }
    }
    val opticalView = androidx.compose.ui.platform.LocalView.current
    val opticalGrid = remember(context, settings.opticalQuality, opticalView.isHardwareAccelerated) {
        credentialOpticalGrid(context, settings.opticalQuality, opticalView.isHardwareAccelerated)
    }
    val logo = remember(settings.logoAssetId, documentKey, assetRevision, title) {
        settings.logoAssetId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) }
            ?: DocumentBrandStore.imageForDocument(context, documentKey, title, "Logo")
    }
    val visible = credentialVisibleFields(fields, settings.visibleFieldsConfigured, settings.visibleFields)
    val sharePayload = remember(documentKey, holderName, visible) {
        buildString {
            append("OWD-CREDENTIAL|1\n")
            append("DOCUMENT=").append(documentKey).append('\n')
            append("HOLDER=").append(holderName).append('\n')
            visible.filter { it.third.isNotBlank() }.forEach { (key, label, value) ->
                append(key).append('=').append(label).append(':').append(value).append('\n')
            }
        }
    }
    val applicationAppearance = LocalApplicationAppearance.current
    val qrBitmap = remember(sharePayload, applicationAppearance.headerEmblem) {
        runCatching {
            // Używamy dokładnie tego samego zasobu co godło w lewym górnym rogu nagłówka.
            val emblem = BitmapFactory.decodeResource(
                context.resources,
                applicationDrawable(
                    context,
                    applicationAppearance.headerEmblem,
                    R.drawable.file_00000000532082108d561dcd2385f8f9
                )
            )
            val hints = mapOf<EncodeHintType, Any>(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
                EncodeHintType.MARGIN to 2
            )
            val matrix = QRCodeWriter().encode(sharePayload, BarcodeFormat.QR_CODE, 480, 480, hints)
            Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).also { bitmap ->
                for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
                if (emblem != null) {
                    val canvas = Canvas(bitmap)
                    // Niewielkie godło (7% szerokości) z białym marginesem ochronnym.
                    // Korekcja H zapewnia większą odporność na uszkodzenia kodu.
                    val emblemSide = matrix.width * 0.07f
                    val padding = matrix.width * 0.018f
                    val boxSide = emblemSide + padding * 2f
                    val left = (matrix.width - boxSide) / 2f
                    val top = (matrix.height - boxSide) / 2f
                    val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        style = Paint.Style.FILL
                    }
                    canvas.drawRoundRect(
                        RectF(left, top, left + boxSide, top + boxSide),
                        boxSide * 0.14f,
                        boxSide * 0.14f,
                        backgroundPaint
                    )
                    val scale = emblemSide / maxOf(emblem.width, emblem.height).toFloat()
                    val drawWidth = emblem.width * scale
                    val drawHeight = emblem.height * scale
                    val destination = RectF(
                        (matrix.width - drawWidth) / 2f,
                        (matrix.height - drawHeight) / 2f,
                        (matrix.width + drawWidth) / 2f,
                        (matrix.height + drawHeight) / 2f
                    )
                    canvas.drawBitmap(
                        emblem,
                        null,
                        destination,
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    )
                    emblem.recycle()
                }
            }
        }.getOrNull()
    }

    Card(
        modifier = Modifier.fillMaxWidth().graphicsLayer {
            // rotationVector łączy żyroskop, akcelerometr i magnetometr, jeśli są dostępne.
            rotationY = if (animationEnabled) (sensorRoll * 0.72f + animationRotation) else animationRotation
            rotationX = if (animationEnabled) -sensorPitch * 0.72f else 0f
            translationX = if (animationEnabled) sensorRoll * 0.35f * density else 0f
            translationY = if (animationEnabled) sensorPitch * 0.18f * density else 0f
            cameraDistance = 28f * density
        },
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        // Granica wzoru graficznego obejmuje kartę wraz z paskiem statusu ważności.
        // Przycisk animacji i trzy okrągłe skróty pozostają poza tą powierzchnią.
        BoxWithConstraints(
            Modifier.fillMaxWidth()
                .aspectRatio(if (horizontal) 1.586f else 0.68f)
                .clip(cardShape)
        ) {
            val cardWidth = maxWidth
            val cardHeight = maxHeight
            val footerHeight = if (horizontal) cardHeight * 0.18f else cardHeight * 0.155f
            val bodyHeight = cardHeight - footerHeight
            val horizontalPadding = (cardWidth * 0.055f).coerceIn(9.dp, 22.dp)
            val verticalPadding = (bodyHeight * 0.045f).coerceIn(8.dp, 18.dp)
            val photoWidth = (cardWidth * if (horizontal) 0.32f else 0.34f).coerceAtLeast(54.dp)
            val photoHeight = (photoWidth * 1.36f).coerceAtMost(bodyHeight * if (horizontal) 0.65f else 0.32f)
            val fieldLabelSize = (cardWidth.value * 0.032f).coerceIn(9f, 13f).sp
            val fieldValueSize = (cardWidth.value * 0.044f).coerceIn(12f, 17f).sp
            val leftColumnWidth = if (horizontal) photoWidth + (cardWidth * 0.045f)
                else maxOf(photoWidth + (cardWidth * 0.045f), 190.dp)
            Box(Modifier.fillMaxSize()) {
                // Awers: jasne, zabezpieczone tło i dwie wyraźne kolumny.
                Box(
                    Modifier.fillMaxWidth().height(bodyHeight)
                ) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                    if (settings.showBackground && background != null) {
                        // Przytnij obraz do proporcji karty, zamiast rozciągać grafikę i jej relief.
                        val backgroundFrameRatio = cardWidth.value / bodyHeight.value.coerceAtLeast(1f)
                        val fittedBackground = remember(background, backgroundFrameRatio) {
                            val sourceRatio = background.width.toFloat() / background.height.coerceAtLeast(1)
                            val cropWidth = if (sourceRatio > backgroundFrameRatio)
                                (background.height * backgroundFrameRatio).toInt().coerceIn(1, background.width)
                            else background.width
                            val cropHeight = if (sourceRatio < backgroundFrameRatio)
                                (background.width / backgroundFrameRatio).toInt().coerceIn(1, background.height)
                            else background.height
                            android.graphics.Bitmap.createBitmap(background,
                                (background.width - cropWidth) / 2, (background.height - cropHeight) / 2,
                                cropWidth, cropHeight)
                        }
                        // Obraz i jego relief współdzielą dokładnie tę samą transformację.
                        Box(Modifier.fillMaxSize().graphicsLayer {
                            translationX = if (animationEnabled) -sensorRoll * 0.20f * density else 0f
                            translationY = if (animationEnabled) sensorPitch * 0.16f * density else 0f
                            scaleX = if (animationEnabled) 1.045f else 1f
                            scaleY = if (animationEnabled) 1.045f else 1f
                        }) {
                            Image(
                                fittedBackground.asImageBitmap(),
                                contentDescription = "Tło dokumentu",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                                alpha = 0.88f
                            )
                            if (animationEnabled) {
                                CredentialBumpMapLayer(
                                    worldLight = worldLight, bitmap = fittedBackground,
                                    strength = settings.bumpMapStrength,
                                    pitch = sensorPitch, roll = sensorRoll,
                                    profile = settings.opticalProfileId,
                                    bitDepth = 8,
                                    columns = opticalGrid.first, rows = opticalGrid.second,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    if (animationEnabled) {
                        // Trzy półprzezroczyste znaki wodne pracują na odrębnych płaszczyznach.
                        CredentialWatermarkLayer(
                            worldLight = worldLight, reliefStrength = settings.watermarkBumpStrength,
                            opticalProfile = settings.opticalProfileId,
                            text = "WZÓR • ${title.uppercase()}",
                            pitch = sensorPitch, roll = sensorRoll, depth = 0.18f,
                            phaseOffset = 0.0f, speedFactor = 0.68f,
                            opacity = 0.075f, textScale = 0.82f
                        )
                        CredentialWatermarkLayer(
                            worldLight = worldLight, reliefStrength = settings.watermarkBumpStrength,
                            opticalProfile = settings.opticalProfileId,
                            text = "OWD • ${documentKey.uppercase()}",
                            pitch = sensorPitch, roll = sensorRoll, depth = 0.48f,
                            phaseOffset = 0.37f, speedFactor = 1.0f,
                            opacity = 0.095f, textScale = 1.0f
                        )
                        CredentialWatermarkLayer(
                            worldLight = worldLight, reliefStrength = settings.watermarkBumpStrength,
                            opticalProfile = settings.opticalProfileId,
                            text = "DOKUMENT • ${title.uppercase()}",
                            pitch = sensorPitch, roll = sensorRoll, depth = 0.78f,
                            phaseOffset = 0.71f, speedFactor = 1.32f,
                            opacity = 0.055f, textScale = 1.18f
                        )

                    }
                    if (animationEnabled && settings.showHologram && settings.hologramAssetId.isNotBlank()) {
                        // Umiejscowienie jest liczone z tych samych wymiarów co hologram.
                        val hologramShadowSide = (cardWidth * 0.22f * settings.hologramScale).coerceIn(42.dp, 112.dp)
                        CredentialCastShadowLayer(
                            worldLight = worldLight, pitch = sensorPitch, roll = sensorRoll, depth = 0.92f,
                            centerX = (1f - (hologramShadowSide / 2f - settings.hologramOffsetX.dp) / cardWidth),
                            centerY = (1f - (hologramShadowSide / 2f - settings.hologramOffsetY.dp) / bodyHeight),
                            widthFraction = hologramShadowSide / cardWidth,
                            heightFraction = hologramShadowSide / bodyHeight, silhouette = hologramSourceBitmap
                        )
                    }
                    if (settings.showHologram && settings.hologramAssetId.isNotBlank()) {
                        Box(
                            Modifier.align(Alignment.BottomEnd)
                                .offset(x = settings.hologramOffsetX.dp, y = settings.hologramOffsetY.dp)
                                .size((cardWidth * 0.22f * settings.hologramScale).coerceIn(42.dp, 112.dp))
                                .graphicsLayer {
                                    translationX = if (animationEnabled) sensorRoll * 0.72f * density else 0f
                                    translationY = if (animationEnabled) -sensorPitch * 0.62f * density else 0f
                                    scaleX = if (animationEnabled) 1.035f else 1f
                                    scaleY = if (animationEnabled) 1.035f else 1f
                                    alpha = settings.hologramAlpha.coerceIn(0f, 1f)
                                }
                        ) {
                            val animatedFrame = rememberHologramFrame(settings.hologramAssetId, animationEnabled)
                            val visibleHologram = animatedFrame ?: hologramSourceBitmap
                            if (visibleHologram != null) {
                                val hologramAspect = visibleHologram.width.toFloat() / visibleHologram.height.coerceAtLeast(1)
                                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    val fittedWidth = minOf(maxWidth, maxHeight * hologramAspect)
                                    val fittedHeight = minOf(maxHeight, maxWidth / hologramAspect)
                                    Box(Modifier.size(fittedWidth, fittedHeight)) {
                                        Image(visibleHologram.asImageBitmap(),
                                            contentDescription = "Hologram",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.FillBounds)
                                        if (animationEnabled && settings.hologramBumpStrength > 0f) {
                                            CredentialBumpMapLayer(
                                                worldLight = worldLight, bitmap = visibleHologram,
                                                strength = settings.hologramBumpStrength,
                                                raylight = false, bitDepth = 8,
                                                pitch = sensorPitch, roll = sensorRoll, profile = settings.opticalProfileId,
                                                columns = opticalGrid.first, rows = opticalGrid.second,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (animationEnabled) {
                        // Współrzędne fotografii i logo wyprowadzamy z geometrii karty.
                        val visualPhotoHeight = photoHeight.coerceAtMost(bodyHeight * 0.65f)
                        val logoShadowSize = (cardWidth * 0.10f).coerceIn(26.dp, 38.dp)
                        val logoShadowAspect = logo?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 1f
                        val logoShadowWidth = logoShadowSize * logoShadowAspect.coerceAtMost(1f)
                        val logoShadowHeight = logoShadowSize / logoShadowAspect.coerceAtLeast(1f)
                        // Cienie kontaktowe osobnych płaszczyzn: fotografia, godło, logo i hologram.
                        if (settings.showPhoto && photo != null) CredentialCastShadowLayer(
                            worldLight = worldLight, pitch = sensorPitch, roll = sensorRoll, depth = 0.70f,
                            centerX = (horizontalPadding + photoWidth / 2f) / cardWidth,
                            centerY = (verticalPadding + visualPhotoHeight / 2f) / bodyHeight,
                            widthFraction = photoWidth / cardWidth,
                            heightFraction = visualPhotoHeight / bodyHeight, silhouette = photo
                        )
                        if (settings.showLogo && logo != null) CredentialCastShadowLayer(
                            worldLight = worldLight, pitch = sensorPitch, roll = sensorRoll, depth = 0.82f,
                            centerX = 1f - (horizontalPadding + logoShadowWidth / 2f) / cardWidth,
                            centerY = (verticalPadding + logoShadowHeight / 2f) / bodyHeight,
                            widthFraction = logoShadowWidth / cardWidth,
                            heightFraction = logoShadowHeight / bodyHeight, silhouette = logo
                        )
                    }
                    Row(
                        Modifier.fillMaxSize().graphicsLayer {
                            // Warstwa zdjęcia, godła, logo i danych ma średnią głębię.
                            translationX = if (animationEnabled) sensorRoll * 0.42f * density else 0f
                            translationY = if (animationEnabled) -sensorPitch * 0.36f * density else 0f
                        }.padding(
                            horizontal = horizontalPadding,
                            vertical = verticalPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy((cardWidth * 0.035f).coerceIn(7.dp, 13.dp)),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            Modifier.width(leftColumnWidth).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy((cardWidth * 0.05f).coerceIn(14.dp, 20.dp)),
                            horizontalAlignment = Alignment.Start
                        ) {
                            if (settings.showPhoto) {
                                val photoFrameShape = androidx.compose.foundation.shape.RoundedCornerShape(9.dp)
                                Box(
                                    Modifier.width(photoWidth)
                                        .height(photoHeight.coerceAtMost(bodyHeight * 0.65f))
                                        .graphicsLayer {
                                            // Fotografia jest osobną, lekko wypukłą płaszczyzną.
                                            translationX = if (animationEnabled) sensorRoll * 0.34f * density else 0f
                                            translationY = if (animationEnabled) -sensorPitch * 0.30f * density else 0f
                                            rotationY = if (animationEnabled) sensorRoll * 0.10f else 0f
                                            rotationX = if (animationEnabled) -sensorPitch * 0.10f else 0f
                                            cameraDistance = 36f * density
                                            scaleX = if (animationEnabled) 1.012f else 1f
                                            scaleY = if (animationEnabled) 1.012f else 1f
                                        }
                                        .shadow(4.dp, photoFrameShape)
                                        .clip(photoFrameShape)
                                        .background(
                                            androidx.compose.ui.graphics.Brush.linearGradient(
                                                listOf(
                                                    Color(0xFFFFFFFF),
                                                    Color(0xFFE5E5E5),
                                                    Color(0xFFB8B8B8),
                                                    Color(0xFFF5F5F5),
                                                    Color(0xFF9E9E9E)
                                                )
                                            )
                                        )
                                        .padding(3.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                                        .background(Color(0xFFE9E6E1)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (photo != null) {
                                        // Wspólny kadr dla obrazu i proceduralnej mapy wysokości.
                                        val frameRatio = ((photoWidth.value - 6f).coerceAtLeast(1f) /
                                            (photoHeight.value - 6f).coerceAtLeast(1f))
                                        val croppedPhoto = remember(photo, frameRatio) {
                                            val sourceRatio = photo.width.toFloat() / photo.height
                                            val cropWidth = if (sourceRatio > frameRatio)
                                                (photo.height * frameRatio).toInt().coerceIn(1, photo.width) else photo.width
                                            val cropHeight = if (sourceRatio < frameRatio)
                                                (photo.width / frameRatio).toInt().coerceIn(1, photo.height) else photo.height
                                            android.graphics.Bitmap.createBitmap(photo,
                                                (photo.width - cropWidth) / 2, (photo.height - cropHeight) / 2,
                                                cropWidth, cropHeight)
                                        }
                                        Image(
                                            croppedPhoto.asImageBitmap(),
                                            contentDescription = "Fotografia posiadacza",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                                            colorFilter = imageFilter
                                        )
                                        if (animationEnabled && settings.photoBumpStrength > 0f) {
                                            CredentialBumpMapLayer(
                                                worldLight = worldLight, bitmap = croppedPhoto, strength = settings.photoBumpStrength,
                                                raylight = false, bitDepth = 8,
                                                pitch = sensorPitch, roll = sensorRoll, profile = settings.opticalProfileId,
                                                columns = opticalGrid.first, rows = opticalGrid.second,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    } else {
                                        Text("FOTOGRAFIA", fontSize = fieldLabelSize, color = Color(0xFF59616A))
                                    }
                                }
                            }
                            Box(Modifier.graphicsLayer {
                                // Godło i flaga tworzą płaszczyznę pośrednią.
                                translationX = if (animationEnabled) sensorRoll * 0.27f * density else 0f
                                translationY = if (animationEnabled) -sensorPitch * 0.24f * density else 0f
                                rotationY = if (animationEnabled) sensorRoll * 0.075f else 0f
                                rotationX = if (animationEnabled) -sensorPitch * 0.075f else 0f
                                cameraDistance = 40f * density
                            }) {
                                LegitimacyHeraldry(
                                    settings = settings,
                                    documentKey = documentKey,
                                    vertical = !horizontal,
                                    assetRevision = assetRevision,
                                    title = title,
                                    opticalLight = if (animationEnabled) worldLight else null,
                                    opticalPitch = sensorPitch,
                                    opticalRoll = sensorRoll
                                )
                            }
                        }

                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy((cardWidth * 0.018f).coerceIn(4.dp, 8.dp))
                        ) {
                            if (settings.showLogo && logo != null) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    val logoSize = (cardWidth * 0.10f).coerceIn(26.dp, 38.dp)
                                    val logoAspect = logo.width.toFloat() / logo.height.coerceAtLeast(1)
                                    Box(Modifier.size(
                                        width = logoSize * logoAspect.coerceAtMost(1f),
                                        height = logoSize / logoAspect.coerceAtLeast(1f)
                                    ).graphicsLayer {
                                                translationX = if (animationEnabled) sensorRoll * 0.48f * density else 0f
                                                translationY = if (animationEnabled) -sensorPitch * 0.40f * density else 0f
                                                rotationY = if (animationEnabled) sensorRoll * 0.12f else 0f
                                                rotationX = if (animationEnabled) -sensorPitch * 0.12f else 0f
                                                cameraDistance = 32f * density
                                    }) {
                                        Image(
                                            logo.asImageBitmap(),
                                            contentDescription = "Logo wystawcy",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.FillBounds
                                        )
                                        if (animationEnabled && settings.logoBumpStrength > 0f) {
                                            CredentialBumpMapLayer(
                                                worldLight = worldLight, bitmap = logo, strength = settings.logoBumpStrength,
                                                raylight = false, bitDepth = 8,
                                                pitch = sensorPitch, roll = sensorRoll, profile = settings.opticalProfileId,
                                                columns = opticalGrid.first, rows = opticalGrid.second,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                            if (horizontal) {
                                Row(
                                    Modifier.fillMaxWidth().weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        Modifier.weight(1f).verticalScroll(rememberScrollState()).graphicsLayer {
                                            translationX = if (animationEnabled) sensorRoll * 0.19f * density else 0f
                                            translationY = if (animationEnabled) -sensorPitch * 0.17f * density else 0f
                                            cameraDistance = 48f * density
                                        },
                                        verticalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        visible.filterIndexed { index, _ -> index % 2 == 0 }.forEach {
                                            CredentialFieldValue(it, fieldLabelSize, fieldValueSize, settings)
                                        }
                                    }
                                    Column(
                                        Modifier.weight(1f).verticalScroll(rememberScrollState()).graphicsLayer {
                                            translationX = if (animationEnabled) sensorRoll * 0.22f * density else 0f
                                            translationY = if (animationEnabled) -sensorPitch * 0.19f * density else 0f
                                            cameraDistance = 48f * density
                                        },
                                        verticalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        visible.filterIndexed { index, _ -> index % 2 == 1 }.forEach {
                                            CredentialFieldValue(it, fieldLabelSize, fieldValueSize, settings)
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                                        .graphicsLayer {
                                            translationX = if (animationEnabled) sensorRoll * 0.20f * density else 0f
                                            translationY = if (animationEnabled) -sensorPitch * 0.18f * density else 0f
                                            cameraDistance = 48f * density
                                        },
                                    verticalArrangement = Arrangement.spacedBy((cardWidth * 0.018f).coerceIn(4.dp, 8.dp))
                                ) {
                                    visible.forEach {
                                        CredentialFieldValue(it, fieldLabelSize, fieldValueSize, settings)
                                    }
                                }
                            }
                        }
                    }
                }

                // Pasek statusu stanowi integralną część karty.
                val statusColor = when (validity) {
                    true -> Color(0xFF43D65F)
                    false -> Color(0xFFFF6B6B)
                    null -> Color(0xFFFFC857)
                }
                val statusLabel = when (validity) {
                    true -> "Dokument ważny"
                    false -> "Dokument nieważny"
                    null -> "Ważność dokumentu nieustalona"
                }
                Row(
                    Modifier.align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(footerHeight)
                        .graphicsLayer {
                            // Pasek statusu ma własną paralaksę, niezależną od treści.
                            translationX = if (animationEnabled) sensorRoll * 0.16f * density else 0f
                            translationY = if (animationEnabled) -sensorPitch * 0.12f * density else 0f
                        }
                        .background(Color(0xFF414047))
                        .padding(horizontal = horizontalPadding, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = when (validity) {
                            true -> Icons.Filled.CheckCircle
                            false -> Icons.Filled.Error
                            null -> Icons.Filled.Info
                        },
                        contentDescription = statusLabel,
                        tint = statusColor,
                        modifier = Modifier.size((cardWidth * 0.052f).coerceIn(22.dp, 30.dp))
                    )
                    Text(
                        statusLabel,
                        fontSize = (cardWidth.value * 0.030f).coerceIn(12f, 16f).sp,
                        color = statusColor,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                }
                if (animationEnabled) {
                    CredentialEdgeRimLayer(
                        pitch = sensorPitch,
                        roll = sensorRoll,
                        modifier = Modifier.fillMaxSize()
                    )
                    CredentialSpecularLayer(
                        pitch = sensorPitch,
                        roll = sensorRoll,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        Button(
            onClick = { animationEnabled = !animationEnabled },
            modifier = Modifier.align(Alignment.CenterHorizontally),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2879D8)),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp)
        ) {
            Text(
                when {
                    animationEnabled && rotationVectorSensor == null -> "Wyłącz animację"
                    animationEnabled -> "Wyłącz animację"
                    else -> "Animuj"
                },
                color = Color.White, fontWeight = FontWeight.SemiBold
            )
        }
        Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                CredentialRoundAction(
                    label = "Udostępnij\nkod QR",
                    icon = {
                        androidx.compose.foundation.Canvas(Modifier.size(30.dp)) {
                            val c = Color(0xFFB9E9FF)
                            val w = 2.2.dp.toPx()
                            val a = size.minDimension * 0.28f
                            val p = 2.dp.toPx()
                            // Narożniki ramki skanowania i ptaszek w jej środku.
                            drawLine(c, androidx.compose.ui.geometry.Offset(p,p), androidx.compose.ui.geometry.Offset(p+a,p), w)
                            drawLine(c, androidx.compose.ui.geometry.Offset(p,p), androidx.compose.ui.geometry.Offset(p,p+a), w)
                            drawLine(c, androidx.compose.ui.geometry.Offset(size.width-p-a,p), androidx.compose.ui.geometry.Offset(size.width-p,p), w)
                            drawLine(c, androidx.compose.ui.geometry.Offset(size.width-p,p), androidx.compose.ui.geometry.Offset(size.width-p,p+a), w)
                            drawLine(c, androidx.compose.ui.geometry.Offset(p,size.height-p-a), androidx.compose.ui.geometry.Offset(p,size.height-p), w)
                            drawLine(c, androidx.compose.ui.geometry.Offset(p,size.height-p), androidx.compose.ui.geometry.Offset(p+a,size.height-p), w)
                            drawLine(c, androidx.compose.ui.geometry.Offset(size.width-p-a,size.height-p), androidx.compose.ui.geometry.Offset(size.width-p,size.height-p), w)
                            drawLine(c, androidx.compose.ui.geometry.Offset(size.width-p,size.height-p-a), androidx.compose.ui.geometry.Offset(size.width-p,size.height-p), w)
                            val check = androidx.compose.ui.graphics.Path().apply {
                                moveTo(size.width*0.29f, size.height*0.52f)
                                lineTo(size.width*0.44f, size.height*0.67f)
                                lineTo(size.width*0.73f, size.height*0.35f)
                            }
                            drawPath(check, c, style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 2.8.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                join = androidx.compose.ui.graphics.StrokeJoin.Round
                            ))
                        }
                    },
                    onClick = { showQr = true }
                )
                CredentialRoundAction(
                    label = "Dane\ndokumentu",
                    icon = {
                        androidx.compose.foundation.Canvas(Modifier.size(width = 36.dp, height = 25.dp)) {
                            val cardBrush = Brush.horizontalGradient(
                                listOf(Color(0xFFE8A8E8), Color(0xFFD8A5F2), Color(0xFFB6B8F5))
                            )
                            drawRoundRect(
                                brush = cardBrush,
                                topLeft = androidx.compose.ui.geometry.Offset(1.dp.toPx(), 2.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(size.width - 2.dp.toPx(), size.height - 4.dp.toPx()),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                            )
                            // Złota kropka wewnątrz karty, przy lewym górnym rogu.
                            drawCircle(
                                color = Color(0xFFFFD45A),
                                radius = 2.3.dp.toPx(),
                                center = androidx.compose.ui.geometry.Offset(6.dp.toPx(), 7.dp.toPx())
                            )
                        }
                    },
                    onClick = { showIdentityDetails = true }
                )
                CredentialRoundAction(
                    label = "Opcje\ndodatkowe",
                    icon = { Icon(Icons.Filled.MoreVert, contentDescription = null, tint = Color(0xFFB9E9FF), modifier = Modifier.size(29.dp)) },
                    onClick = { showShortcuts = true }
                )
        }
    }
    if (showQr) {
        AlertDialog(
            onDismissRequest = { showQr = false },
            title = { Text("Kod QR danych legitymacji") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (qrBitmap != null) {
                        Image(qrBitmap.asImageBitmap(), contentDescription = "Kod QR zawierający dane legitymacji",
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f))
                    } else {
                        Text("Nie udało się utworzyć kodu QR. Ogranicz liczbę lub długość pól dokumentu.")
                    }
                    Text("Kod zawiera widoczne dane tej legitymacji i można go odczytać zgodnym skanerem QR. To lokalny zapis danych, a nie urzędowe potwierdzenie dokumentu.",
                        style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        runCatching {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title)
                                putExtra(Intent.EXTRA_TEXT, sharePayload)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Udostępnij dane kodu QR"))
                        }
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Udostępnij")
                    }
                    TextButton(onClick = { showQr = false }) { Text("Zamknij") }
                }
            }
        )
    }
    if (showIdentityDetails) {
        AlertDialog(
            onDismissRequest = { showIdentityDetails = false },
            title = { Text("Dane dokumentu") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    visible.forEach { (_, label, value) ->
                        if (value.isNotBlank()) {
                            Text(label, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showIdentityDetails = false }) { Text("Zamknij") } }
        )
    }
    if (showShortcuts) {
        AlertDialog(
            onDismissRequest = { showShortcuts = false },
            title = { Text("Pozostałe skróty") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showShortcuts = false
                        runCatching {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title)
                                putExtra(Intent.EXTRA_TEXT, sharePayload)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Udostępnij dane legitymacji"))
                        }
                    }) { Icon(Icons.Filled.Share, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Udostępnij dane") }
                    TextButton(onClick = { showShortcuts = false; showInfo = true }) {
                        Icon(Icons.Filled.Info, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Informacje o dokumencie")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showShortcuts = false }) { Text("Zamknij") } }
        )
    }
    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Informacje o legitymacji") },
            text = {
                Text("Status ważności jest wyliczany lokalnie z wprowadzonych danych i terminu ważności. Kod QR oraz udostępniany opis zawierają dane zapisane w tej aplikacji; same w sobie nie potwierdzają autentyczności ani umocowania wystawcy.")
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Rozumiem") } }
        )
    }
}

@Composable
private fun CredentialRoundAction(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.width(104.dp).clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            Modifier.size(66.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(Color(0xFF747780)),
            contentAlignment = Alignment.Center
        ) { icon() }
        Text(label, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
internal fun CredentialValidityTile(valid: Boolean?) {
    val label = when (valid) {
        true -> "Dokument ważny"
        false -> "Dokument nieważny"
        null -> "Ważność dokumentu nieustalona"
    }
    val tint = when (valid) {
        true -> Color(0xFF238548)
        false -> Color(0xFFB3261E)
        null -> Color(0xFF9A6700)
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when (valid) {
                    true -> Icons.Filled.CheckCircle
                    false -> Icons.Filled.Error
                    null -> Icons.Filled.Info
                },
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(30.dp)
            )
            Text(label, fontSize = 15.sp, color = tint, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CredentialWatermarkLayer(
    worldLight: FloatArray,
    reliefStrength: Float,
    opticalProfile: String,
    text: String,
    pitch: Float,
    roll: Float,
    depth: Float,
    phaseOffset: Float,
    speedFactor: Float,
    opacity: Float,
    textScale: Float
) {
    var phase by remember(text) { mutableFloatStateOf(0f) }
    LaunchedEffect(text) {
        while (true) {
            withFrameNanos { frameTime ->
                phase = ((frameTime / 1_000_000_000f + phaseOffset) % 8f) / 8f
            }
        }
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            // Każda płaszczyzna ma inną głębokość i własny kierunek paralaksy.
            translationX = roll * (0.12f + depth * 0.42f) * density
            translationY = -pitch * (0.10f + depth * 0.34f) * density
            rotationX = -pitch * depth * 0.055f
            rotationY = roll * depth * 0.055f
            rotationZ = (roll * 0.025f - pitch * 0.012f) * depth
            cameraDistance = 32f * density
            scaleX = 1.025f + depth * 0.012f
            scaleY = 1.025f + depth * 0.012f
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val ratio = (maxWidth.value / maxHeight.value.coerceAtLeast(1f)).coerceIn(0.25f, 4f)
            val pattern = remember(text, ratio, textScale) {
                val w = 512
                val h = (w / ratio).toInt().coerceIn(128, 1024)
                android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
                    val canvas = android.graphics.Canvas(bitmap)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        textSize = w * 0.035f * textScale
                        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                    }
                    val stepX = maxOf(w * 0.62f, paint.measureText(text.take(72)) + 16f)
                    val stepY = h * 0.28f
                    for (row in -2..6) {
                        var x = -stepX + if (row % 2 == 0) 0f else stepX * 0.42f
                        while (x < w) {
                            canvas.drawText(text.take(72), x, row * stepY, paint)
                            x += stepX
                        }
                    }
                }
            }
            val angle = -24f + depth * 3f
            val radians = angle * kotlin.math.PI / 180.0
            val c = kotlin.math.cos(radians).toFloat()
            val sn = kotlin.math.sin(radians).toFloat()
            val localLight = floatArrayOf(c * worldLight[0] + sn * worldLight[1],
                -sn * worldLight[0] + c * worldLight[1], worldLight[2])
            Box(Modifier.fillMaxSize().graphicsLayer {
                alpha = opacity
                rotationZ = angle
                translationX = (phase - 0.5f) * size.width * 0.18f * speedFactor
                scaleX = 1.35f
                scaleY = 1.35f
            }) {
                Image(pattern.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                if (reliefStrength > 0f) {
                    CredentialBumpMapLayer(worldLight = localLight, bitmap = pattern,
                        strength = reliefStrength, pitch = pitch, roll = roll,
                        profile = opticalProfile, bitDepth = 8, raylight = false,
                        borderWidth = 0f, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

private data class CredentialOpticalMaps(
    val heights: FloatArray,
    val normals: FloatArray,
    val gloss: FloatArray
)

private fun credentialOpticalGrid(context: Context, preference: String, hardwareAccelerated: Boolean): Pair<Int, Int> {
    // Gęstsza siatka zwiększa rozdzielczość pochodnych Sobela na urządzeniach
    // korzystających ze ścieżki CPU. Shader GPU próbuje bezpośrednio źródłową bitmapę.
    if (preference == "performance" || !hardwareAccelerated) return 48 to 72
    if (preference == "balanced") return 96 to 144
    if (preference == "quality") return 160 to 240
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val lowRam = activityManager?.isLowRamDevice == true || (activityManager?.memoryClass ?: 128) < 192
    val refreshRate = if (Build.VERSION.SDK_INT >= 30) {
        context.display?.refreshRate ?: 60f
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager)?.defaultDisplay?.refreshRate ?: 60f
    }
    return if (lowRam || refreshRate < 55f) 48 to 72 else 96 to 144
}

private fun credentialTextReliefBitmap(text: String): android.graphics.Bitmap =
    android.graphics.Bitmap.createBitmap(1024, 256, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 72f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        canvas.drawText(text.take(48), 512f, 150f, paint)
    }

private fun credentialBumpMapBitmap(
    context: Context,
    assetId: String,
    fallback: android.graphics.Bitmap?
): android.graphics.Bitmap? {
    if (assetId.isBlank()) return fallback
    val asset = DocumentBrandStore.list(context).firstOrNull { it.id == assetId } ?: return fallback
    if (asset.file.startsWith("resource:")) {
        val resourceName = asset.file.removePrefix("resource:")
        val resourceId = context.resources.getIdentifier(resourceName, "drawable", context.packageName)
        if (resourceId == 0) return fallback
        return runCatching {
            val drawable = context.getDrawable(resourceId) ?: return fallback
            val side = 512
            android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
                drawable.setBounds(0, 0, side, side)
                drawable.draw(android.graphics.Canvas(bitmap))
            }
        }.getOrElse { fallback }
    }
    val bytes = DocumentBrandStore.fileBytes(context, assetId, asset) ?: return fallback
    val isSvg = asset.mimeType.equals("image/svg+xml", true) ||
        asset.file.endsWith(".svg", true) ||
        bytes.toString(Charsets.UTF_8).contains("<svg", ignoreCase = true)
    if (!isSvg) {
        return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: fallback
    }
    return runCatching {
        require(SvgSafetyValidator.looksLikeSvg(bytes)) { "Wybrany zasób nie jest poprawnym SVG." }
        SvgSafetyValidator.validate(bytes)
        val svg = com.caverock.androidsvg.SVG.getFromString(bytes.toString(Charsets.UTF_8))
        val side = 512
        android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
            svg.renderToCanvas(canvas, android.graphics.RectF(0f, 0f, side.toFloat(), side.toFloat()))
        }
    }.getOrElse { fallback }
}

@Composable
private fun CredentialEdgeRimLayer(
    pitch: Float,
    roll: Float,
    modifier: Modifier = Modifier
) {
    ComposeCanvas(modifier.graphicsLayer {
        translationX = roll * 0.08f * density
        translationY = -pitch * 0.08f * density
    }) {
        val verticalLight = (0.5f - pitch / 48f).coerceIn(0f, 1f)
        val horizontalLight = (0.5f + roll / 48f).coerceIn(0f, 1f)
        val edgeAlpha = (0.035f + (kotlin.math.abs(pitch) + kotlin.math.abs(roll)) * 0.0018f)
            .coerceIn(0.035f, 0.105f)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = edgeAlpha * (0.55f + verticalLight)),
                    Color(0xFF9EDFFF).copy(alpha = edgeAlpha * 0.18f),
                    Color.Transparent
                ),
                start = androidx.compose.ui.geometry.Offset(0f, 0f),
                end = androidx.compose.ui.geometry.Offset(size.width, size.height * 0.22f)
            )
        )
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFFB9E9FF).copy(alpha = edgeAlpha * (0.35f + horizontalLight)),
                    Color.Transparent
                ),
                start = androidx.compose.ui.geometry.Offset(0f, size.height * 0.35f),
                end = androidx.compose.ui.geometry.Offset(size.width, size.height * 0.65f)
            )
        )
        val stroke = (size.minDimension * 0.0032f).coerceIn(0.7f, 1.5f)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = edgeAlpha),
                    Color.Transparent,
                    Color(0xFF8BDFFF).copy(alpha = edgeAlpha * 0.75f)
                ),
                start = androidx.compose.ui.geometry.Offset(0f, 0f),
                end = androidx.compose.ui.geometry.Offset(size.width, size.height)
            ),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx())
        )
    }
}

internal const val CREDENTIAL_OPTICAL_AGSL = """
uniform shader source;
uniform float2 resolution;
uniform float2 mapStep;
uniform float3 lightDir;
uniform float2 tilt;
uniform float time;
uniform float strength;
uniform float profile;
uniform float bitDepth;
uniform float borderWidth;
uniform float borderHeight;
uniform float borderRadius;
float frameDistance(float2 p) {
    float2 edge = min(p, resolution - p) / max(mapStep, float2(0.001));
    float r = min(borderRadius, min(resolution.x / mapStep.x, resolution.y / mapStep.y) * 0.5);
    float2 q = float2(r) - edge;
    return r - (length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0));
}

float contourAt(float2 p, float alpha) {
    if (borderWidth <= 0.0 || borderHeight <= 0.0 || alpha <= 0.0) return 0.0;
    float2 dx = float2(mapStep.x * borderWidth, 0.0);
    float2 dy = float2(0.0, mapStep.y * borderWidth);
    float neighbor = min(min(float(source.eval(p - dx).a), float(source.eval(p + dx).a)),
                         min(float(source.eval(p - dy).a), float(source.eval(p + dy).a)));
    return clamp(alpha - neighbor, 0.0, 1.0);
}
float rawHeightAt(float2 p) {
    half4 c = source.eval(p);
    float alpha = float(c.a);
    // BitmapShader zwraca kanały RGB z premultiplikowanym alfa.
    float3 straightRgb = float3(c.r, c.g, c.b) / max(alpha, 0.001);
    float luminance = dot(straightRgb, float3(0.2126, 0.7152, 0.0722));
    float levels = exp2(clamp(bitDepth, 4.0, 8.0)) - 1.0;
    luminance = floor(clamp(luminance, 0.0, 1.0) * levels + 0.5) / levels;
    float distance = frameDistance(p);
    float border = borderWidth > 0.0 && distance >= 0.0 ? 1.0 - smoothstep(0.0, max(borderWidth, 0.001), distance) : 0.0;
    float height = max(alpha * (0.22 + clamp(luminance, 0.0, 1.0) * 0.78), max(border, contourAt(p, alpha)) * borderHeight);
    return floor(clamp(height, 0.0, 1.0) * levels + 0.5) / levels;
}

// Combined Gaussian 3x3 and Sobel 3x3 convolution. Both gradients
// share the same 24 non-central samples of a 5x5 neighborhood.
// The integer weights are the separable kernels [1,4,6,4,1] and
// [-1,-2,0,2,1], normalized by the original Gaussian factor of 16.
half4 main(float2 p) {
    float2 dx = float2(mapStep.x, 0.0);
    float2 dy = float2(0.0, mapStep.y);
    float gx = 0.0;
    float gy = 0.0;
    if (strength > 0.0) {
        float h00 = rawHeightAt(p + -2.0 * dx + -2.0 * dy);
        float h10 = rawHeightAt(p + -1.0 * dx + -2.0 * dy);
        float h20 = rawHeightAt(p + 0.0 * dx + -2.0 * dy);
        float h30 = rawHeightAt(p + 1.0 * dx + -2.0 * dy);
        float h40 = rawHeightAt(p + 2.0 * dx + -2.0 * dy);
        float h01 = rawHeightAt(p + -2.0 * dx + -1.0 * dy);
        float h11 = rawHeightAt(p + -1.0 * dx + -1.0 * dy);
        float h21 = rawHeightAt(p + 0.0 * dx + -1.0 * dy);
        float h31 = rawHeightAt(p + 1.0 * dx + -1.0 * dy);
        float h41 = rawHeightAt(p + 2.0 * dx + -1.0 * dy);
        float h02 = rawHeightAt(p + -2.0 * dx + 0.0 * dy);
        float h12 = rawHeightAt(p + -1.0 * dx + 0.0 * dy);
        float h32 = rawHeightAt(p + 1.0 * dx + 0.0 * dy);
        float h42 = rawHeightAt(p + 2.0 * dx + 0.0 * dy);
        float h03 = rawHeightAt(p + -2.0 * dx + 1.0 * dy);
        float h13 = rawHeightAt(p + -1.0 * dx + 1.0 * dy);
        float h23 = rawHeightAt(p + 0.0 * dx + 1.0 * dy);
        float h33 = rawHeightAt(p + 1.0 * dx + 1.0 * dy);
        float h43 = rawHeightAt(p + 2.0 * dx + 1.0 * dy);
        float h04 = rawHeightAt(p + -2.0 * dx + 2.0 * dy);
        float h14 = rawHeightAt(p + -1.0 * dx + 2.0 * dy);
        float h24 = rawHeightAt(p + 0.0 * dx + 2.0 * dy);
        float h34 = rawHeightAt(p + 1.0 * dx + 2.0 * dy);
        float h44 = rawHeightAt(p + 2.0 * dx + 2.0 * dy);
        gx = (
            - h00 - 2.0 * h10 + 2.0 * h30 + h40
            - 4.0 * h01 - 8.0 * h11 + 8.0 * h31 + 4.0 * h41
            - 6.0 * h02 - 12.0 * h12 + 12.0 * h32 + 6.0 * h42
            - 4.0 * h03 - 8.0 * h13 + 8.0 * h33 + 4.0 * h43
            - h04 - 2.0 * h14 + 2.0 * h34 + h44
        ) / 16.0;
        gy = (
            - h00 - 4.0 * h10 - 6.0 * h20 - 4.0 * h30
            - h40 - 2.0 * h01 - 8.0 * h11 - 12.0 * h21
            - 8.0 * h31 - 2.0 * h41 + 2.0 * h03 + 8.0 * h13
            + 12.0 * h23 + 8.0 * h33 + 2.0 * h43 + h04
            + 4.0 * h14 + 6.0 * h24 + 4.0 * h34 + h44
        ) / 16.0;
    }
    float2 slope = clamp(float2(-gx, -gy) * 1.8 * strength, float2(-1.4), float2(1.4));
    float3 normal = normalize(float3(slope, 1.0));
    float3 light = lightDir / max(length(lightDir), 0.0001);
    float3 view = normalize(float3(tilt.y * 0.65, -tilt.x * 0.65, 1.0));
    float3 halfVector = light + view;
    float3 halfway = halfVector / max(length(halfVector), 0.0001);
    float diffuse = max(dot(normal, light), 0.0);
    float occlusion = 0.0;
    if (light.z > 0.05 && strength > 0.0) {
        float baseHeight = rawHeightAt(p);
        for (int i = 1; i <= 4; ++i) {
            float step = float(i);
            float2 q = p + light.xy * mapStep * step;
            float rayHeight = baseHeight + light.z * step / max(strength * 4.0, 0.1);
            occlusion = max(occlusion, smoothstep(0.0, 0.12, rawHeightAt(q) - rayHeight));
            if (occlusion >= 0.999) break;
        }
    }
    diffuse *= 1.0 - occlusion;

    half4 center = source.eval(p);
    float distance = frameDistance(p);
    float centerAlpha = max(float(center.a), (borderWidth > 0.0 && distance >= 0.0 ? 1.0 - smoothstep(0.0, max(borderWidth, 0.001), distance) : 0.0) * borderHeight);
    centerAlpha = max(centerAlpha, contourAt(p, float(center.a)) * borderHeight);
    float3 centerRgb = float3(center.r, center.g, center.b) / max(float(center.a), 0.001);
    float centerLuma = clamp(dot(centerRgb, float3(0.2126, 0.7152, 0.0722)), 0.0, 1.0);
    centerAlpha = clamp(centerAlpha, 0.0, 1.0);
    float gloss = centerAlpha * (0.18 + centerLuma * 0.82);
    float shininess = profile < 0.5 ? 8.0 : (profile > 1.5 ? 48.0 : 24.0);
    float specular = diffuse > 0.0 ? pow(max(dot(normal, halfway), 0.0), shininess) * gloss : 0.0;
    float grazing = 1.0 - clamp(dot(normal, view), 0.0, 1.0);
    float grazingSquared = grazing * grazing;
    float fresnel = grazingSquared * grazingSquared * grazing;
    float phase = dot(p / resolution, float2(2.4, 1.7)) + time * 6.2831853;
    float interference = profile > 2.5 ? 0.5 + 0.5 * sin(phase * 18.0 + (normal.x + normal.y) * 3.0) : 0.0;

    float gain = profile < 0.5 ? 0.45 : (profile > 2.5 ? 1.55 : (profile > 1.5 ? 1.30 : 1.0));
    float alpha = clamp((diffuse * 0.035 + specular * 0.18 + fresnel * 0.22) * gain, 0.0, 0.30);
    float3 neutral = float3(0.72, 0.88, 1.0);
    float3 tint = neutral;
    if (profile > 2.5) {
        float3 spectral = float3(
            0.72 + 0.22 * sin(phase * 6.0),
            0.78 + 0.18 * sin(phase * 6.0 + 2.1),
            0.92 + 0.08 * sin(phase * 6.0 + 4.2)
        );
        tint = mix(neutral, spectral, 0.35 + interference * 0.45);
    }
    float finalAlpha = alpha * centerAlpha * (profile > 2.5 ? (0.78 + interference * 0.22) : 1.0);
    // AGSL zwraca kolor z premultiplikowanym kanałem alfa, zgodnie z kompozycją Android Canvas.
    float shadowAlpha = occlusion * centerAlpha * 0.22;
    return half4(half3(tint * finalAlpha * (1.0 - shadowAlpha)), half(finalAlpha * (1.0 - shadowAlpha) + shadowAlpha));
}
""";

@Composable
private fun CredentialBumpMapLayer(
    worldLight: FloatArray,
    bitmap: android.graphics.Bitmap,
    strength: Float = 1f,
    pitch: Float,
    roll: Float,
    profile: String = "balanced",
    bitDepth: Int = 8,
    columns: Int = 48,
    rows: Int = 72,
    raylight: Boolean = true,
    borderWidth: Float = 2f,
    borderHeight: Float = 0.65f,
    borderRadius: Float = 0f,
    modifier: Modifier = Modifier
) {
    // RuntimeShader wymaga renderowania sprzętowego. W podglądach,
    // testach i oknach używających software Canvas pozostaje ścieżka Compose.
    val hardwareAccelerated = androidx.compose.ui.platform.LocalView.current.isHardwareAccelerated
    // RuntimeShader is independent of bitmap frames: keep one shader instance per layer.
    val gpuShader = remember(hardwareAccelerated) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && hardwareAccelerated) {
            runCatching { android.graphics.RuntimeShader(CREDENTIAL_OPTICAL_AGSL) }.getOrNull()
        } else null
    }
    if (gpuShader != null) {
        CredentialGpuOpticalLayer(
            bitmap = bitmap, shader = gpuShader, strength = strength, pitch = pitch, roll = roll, worldLight = worldLight,
            profile = profile, bitDepth = bitDepth, columns = columns, raylight = raylight, borderWidth = borderWidth, borderHeight = borderHeight, borderRadius = borderRadius, modifier = modifier
        )
        return
    }
    // Zgodnościowy wariant Compose pozostaje dostępny dla Androida 8–12 i shaderów niedostępnych.
    val opticalMaps = remember(bitmap, strength, columns, rows, bitDepth, borderWidth, borderHeight, borderRadius) {
        // Próbkowanie ma ograniczony rozmiar, niezależny od rozdzielczości
        // fotografii źródłowej; jedna operacja getPixels zastępuje tysiące wywołań getPixel.
        val sampleLimit = (maxOf(columns, rows) * 3).coerceIn(256, 1024)
        val scale = (sampleLimit.toFloat() / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
        val sampleBitmap = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        ) else bitmap
        val readableBitmap = try {
            if (Build.VERSION.SDK_INT >= 26 && sampleBitmap.config == android.graphics.Bitmap.Config.HARDWARE) {
                checkNotNull(sampleBitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)) {
                    "Cannot allocate readable relief bitmap"
                }
            } else sampleBitmap
        } catch (failure: Throwable) {
            if (sampleBitmap !== bitmap) sampleBitmap.recycle()
            throw failure
        }
        val sourceWidth = readableBitmap.width
        val sourceHeight = readableBitmap.height
        val sourcePixels = IntArray(sourceWidth * sourceHeight)
        try {
            readableBitmap.getPixels(sourcePixels, 0, sourceWidth, 0, 0, sourceWidth, sourceHeight)
        } finally {
            if (readableBitmap !== sampleBitmap) readableBitmap.recycle()
            if (sampleBitmap !== bitmap) sampleBitmap.recycle()
        }
        fun pixelAt(x: Int, y: Int): Int =
            sourcePixels[y.coerceIn(0, sourceHeight - 1) * sourceWidth +
                x.coerceIn(0, sourceWidth - 1)]
        val heights = FloatArray(columns * rows)
        val normals = FloatArray(columns * rows * 2)
        val gloss = FloatArray(columns * rows)
        val dx = (sourceWidth.toFloat() / columns * borderWidth).roundToInt().coerceAtLeast(1)
        val dy = (sourceHeight.toFloat() / rows * borderWidth).roundToInt().coerceAtLeast(1)
        val radius = borderRadius.coerceAtMost(minOf(columns, rows) * 0.5f)
        fun luminance(pixel: Int): Float {
            val red = android.graphics.Color.red(pixel) / 255f
            val green = android.graphics.Color.green(pixel) / 255f
            val blue = android.graphics.Color.blue(pixel) / 255f
            val luminance = red * 0.2126f + green * 0.7152f + blue * 0.0722f
            val alpha = android.graphics.Color.alpha(pixel) / 255f
            // W SVG przezroczystość wyznacza obrys, a jasność wnętrza — wysokość reliefu.
            val quantized = CredentialReliefMap.quantizeLuminance(luminance, bitDepth)
            return alpha * (0.22f + quantized * 0.78f)
        }
        for (y in 0 until rows) {
            for (x in 0 until columns) {
                val px = ((x + 0.5f) / columns * sourceWidth).toInt().coerceIn(0, sourceWidth - 1)
                val py = ((y + 0.5f) / rows * sourceHeight).toInt().coerceIn(0, sourceHeight - 1)
                val sample = y * columns + x
                val ex = minOf(x, columns - 1 - x).toFloat()
                val ey = minOf(y, rows - 1 - y).toFloat()
                val qx = radius - ex
                val qy = radius - ey
                val edgeDistance = radius - (kotlin.math.sqrt(maxOf(qx, 0f) * maxOf(qx, 0f) + maxOf(qy, 0f) * maxOf(qy, 0f)) + minOf(maxOf(qx, qy), 0f))
                val edgeFraction = if (borderWidth > 0f && edgeDistance >= 0f) (1f - edgeDistance / borderWidth).coerceIn(0f, 1f) else 0f
                val sourcePixel = pixelAt(px, py)
                val alphaCenter = android.graphics.Color.alpha(sourcePixel) / 255f
                val adjacentAlpha = if (borderWidth > 0f && borderHeight > 0f && alphaCenter > 0f) minOf(
                    android.graphics.Color.alpha(pixelAt((px - dx).coerceIn(0, sourceWidth - 1), py)),
                    android.graphics.Color.alpha(pixelAt((px + dx).coerceIn(0, sourceWidth - 1), py)),
                    android.graphics.Color.alpha(pixelAt(px, (py - dy).coerceIn(0, sourceHeight - 1))),
                    android.graphics.Color.alpha(pixelAt(px, (py + dy).coerceIn(0, sourceHeight - 1)))
                ) / 255f else alphaCenter
                val contour = if (borderWidth > 0f) (alphaCenter - adjacentAlpha).coerceIn(0f, 1f) else 0f
                val border = maxOf(contour, edgeFraction * edgeFraction * (3f - 2f * edgeFraction)) * borderHeight
                heights[sample] = CredentialReliefMap.quantizeLuminance(maxOf(luminance(sourcePixel), border), bitDepth)
                // Mapa połysku jest osobnym kanałem i nie zależy od pochodnych wysokości.
                val sourceAlpha = alphaCenter
                val sourceLuma = (android.graphics.Color.red(sourcePixel) * 0.2126f +
                    android.graphics.Color.green(sourcePixel) * 0.7152f +
                    android.graphics.Color.blue(sourcePixel) * 0.0722f) / 255f
                gloss[sample] = maxOf(sourceAlpha * (0.18f + sourceLuma * 0.82f), border).coerceIn(0f, 1f)
            }
        }
        // Wygładzenie Gaussa usuwa schodki pikseli i stabilizuje cienie na krawędziach.
        val smoothedHeights = CredentialReliefMap.gaussianSmooth(heights, columns, rows)
        fun heightAt(x: Int, y: Int): Float =
            smoothedHeights[y.coerceIn(0, rows - 1) * columns + x.coerceIn(0, columns - 1)]
        // Drugi przebieg Sobela pracuje już na niezależnej, pełnej siatce mapy wysokości.
        for (y in 0 until rows) {
            for (x in 0 until columns) {
                val gx = -heightAt(x - 1, y - 1) + heightAt(x + 1, y - 1) -
                    2f * heightAt(x - 1, y) + 2f * heightAt(x + 1, y) -
                    heightAt(x - 1, y + 1) + heightAt(x + 1, y + 1)
                val gy = -heightAt(x - 1, y - 1) - 2f * heightAt(x, y - 1) -
                    heightAt(x + 1, y - 1) + heightAt(x - 1, y + 1) +
                    2f * heightAt(x, y + 1) + heightAt(x + 1, y + 1)
                val normalIndex = (y * columns + x) * 2
                normals[normalIndex] = (-gx * 1.8f * strength).coerceIn(-1.4f, 1.4f)
                normals[normalIndex + 1] = (-gy * 1.8f * strength).coerceIn(-1.4f, 1.4f)
            }
        }
        CredentialOpticalMaps(heights = smoothedHeights, normals = normals, gloss = gloss)
    }
    // Matowy, zrównoważony i błyszczący relief reaguje na czujniki, lecz
    // nie wymaga osobnego odświeżania fazy w każdej klatce.
    val animateOptics = raylight || profile == "holographic"
    var phase by remember(bitmap, columns, rows) { mutableFloatStateOf(0f) }
    val displayRate = (androidx.compose.ui.platform.LocalView.current.display?.refreshRate ?: 60f)
        .let { if (it.isFinite() && it > 0f) it.coerceIn(30f, 120f) else 60f }
    LaunchedEffect(bitmap, columns, rows, displayRate, animateOptics) {
        if (!animateOptics) return@LaunchedEffect
        var lastUpdateNanos = 0L
        var previousFrameNanos = 0L
        var slowFrames = 0
        var stableFrames = 0
        val targetFrameNanos = (1_000_000_000f / displayRate).toLong()
        val normalInterval = if (columns <= 24) maxOf(targetFrameNanos, 33_000_000L)
            else targetFrameNanos
        var adaptiveInterval = normalInterval
        while (true) {
            withFrameNanos { frameTime ->
                if (previousFrameNanos != 0L) {
                    val frameCost = frameTime - previousFrameNanos
                    if (frameCost > targetFrameNanos * 1.45f) {
                        slowFrames++
                        stableFrames = 0
                    } else if (frameCost < targetFrameNanos * 1.18f) {
                        stableFrames++
                        slowFrames = (slowFrames - 1).coerceAtLeast(0)
                    }
                    if (slowFrames >= 4) {
                        adaptiveInterval = maxOf(normalInterval, 33_000_000L)
                        slowFrames = 0
                    }
                    if (stableFrames >= 90) {
                        adaptiveInterval = normalInterval
                        stableFrames = 0
                    }
                }
                previousFrameNanos = frameTime
                if (lastUpdateNanos == 0L || frameTime - lastUpdateNanos >= adaptiveInterval) {
                    phase = (frameTime % 7_000_000_000L).toFloat() / 7_000_000_000f
                    lastUpdateNanos = frameTime
                }
            }
        }
    }
    ComposeCanvas(
        modifier
    ) {
        val cellWidth = size.width / columns
        val cellHeight = size.height / rows
        // Światło kierunkowe porusza się przeciwnie do pochylenia urządzenia.
        val lightX = worldLight[0]
        val lightY = worldLight[1]
        val lightZ = worldLight[2]
        val lightLength = kotlin.math.sqrt(lightX * lightX + lightY * lightY + lightZ * lightZ).coerceAtLeast(0.0001f)
        val lx = lightX / lightLength
        val ly = lightY / lightLength
        val lz = lightZ / lightLength
        val vx = roll / 24f * 0.65f
        val vy = -pitch / 24f * 0.65f
        val viewLength = kotlin.math.sqrt(vx * vx + vy * vy + 1f)
        val hx = lx + vx / viewLength
        val hy = ly + vy / viewLength
        val hz = lz + 1f / viewLength
        val halfLength = kotlin.math.sqrt(hx * hx + hy * hy + hz * hz).coerceAtLeast(0.0001f)
        val shininess = when (profile) { "matte" -> 8.0; "glossy", "holographic" -> 48.0; else -> 24.0 }
        val holographic = profile == "holographic"
        val profileGain = when (profile) {
            "matte" -> 0.45f
            "glossy" -> 1.30f
            "holographic" -> 1.55f
            else -> 1f
        }
        for (y in 0 until rows) {
            for (x in 0 until columns) {
                val sample = y * columns + x
                val index = sample * 2
                val nx = opticalMaps.normals[index]
                val ny = opticalMaps.normals[index + 1]
                val nz = 1f
                val normalLength = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
                var occlusion = 0f
                if (lz > 0.05f && strength > 0f) {
                    val baseHeight = opticalMaps.heights[sample]
                    for (step in 1..4) {
                        val sx = (x + lx * step).roundToInt().coerceIn(0, columns - 1)
                        val sy = (y + ly * step).roundToInt().coerceIn(0, rows - 1)
                        val rayHeight = baseHeight + lz * step / (strength * 4f).coerceAtLeast(0.1f)
                        val excess = ((opticalMaps.heights[sy * columns + sx] - rayHeight) / 0.12f).coerceIn(0f, 1f)
                        occlusion = maxOf(occlusion, excess * excess * (3f - 2f * excess))
                        if (occlusion >= 0.999f) break
                    }
                }
                val diffuse = ((nx * lx + ny * ly + nz * lz) / normalLength).coerceAtLeast(0f) * (1f - occlusion)
                if (occlusion > 0.008f) {
                    drawRect(
                        color = Color.Black.copy(alpha = occlusion * opticalMaps.gloss[sample] * 0.22f),
                        topLeft = androidx.compose.ui.geometry.Offset(x * cellWidth, y * cellHeight),
                        size = androidx.compose.ui.geometry.Size(cellWidth + 0.7f, cellHeight + 0.7f)
                    )
                }
                // Składowa zwierciadlana podbija krawędzie reliefu jak na lakierowanej powierzchni.
                val normalHalf = ((nx * hx + ny * hy + nz * hz) / (normalLength * halfLength)).coerceIn(0f, 1f)
                val specular = if (diffuse > 0f) normalHalf.toDouble().pow(shininess).toFloat() * opticalMaps.gloss[sample] else 0f
                // Fresnel: odbicie rośnie przy obserwacji powierzchni pod małym kątem.
                val viewDot = ((nx * vx + ny * vy + nz) / (normalLength * viewLength)).coerceIn(0f, 1f)
                val grazing = 1f - viewDot
                val grazingSquared = grazing * grazing
                val fresnel = grazingSquared * grazingSquared * grazing
                val interference = if (holographic) {
                    val diffractionPhase = nx * 2.4f + ny * 1.7f + phase * 6.28318f + x * 0.11f + y * 0.07f
                    (0.5f + 0.5f * kotlin.math.sin(diffractionPhase * 3.2f)).coerceIn(0f, 1f)
                } else 0f
                val alpha = ((diffuse * 0.025f + specular * 0.22f + fresnel * 0.17f) * profileGain * opticalMaps.gloss[sample])
                    .coerceIn(0f, 0.28f)
                if (alpha > 0.008f) {
                    val spectral = if (holographic) {
                        when ((x + y + (interference * 4f).toInt()) % 4) {
                            0 -> Color(0xFF8DE8FF)
                            1 -> Color(0xFFD7B8FF)
                            2 -> Color(0xFFFFD7A8)
                            else -> Color(0xFFB8FFD9)
                        }
                    } else Color(0xFFDAF4FF)
                    drawRect(
                        color = spectral.copy(alpha = (alpha * if (holographic) (0.78f + interference * 0.22f) else 1f).coerceIn(0f, 0.30f)),
                        topLeft = androidx.compose.ui.geometry.Offset(x * cellWidth, y * cellHeight),
                        size = androidx.compose.ui.geometry.Size(cellWidth + 0.7f, cellHeight + 0.7f)
                    )
                }
            }
        }
        if (raylight) {
        // Promień światła (raylight): szeroki pas i wąska, intensywniejsza krawędź.
        val rayPosition = (phase * 1.55f - 0.25f) * size.width + roll * size.width * 0.004f
        val rayStart = androidx.compose.ui.geometry.Offset(rayPosition, -size.height * 0.12f)
        val rayEnd = androidx.compose.ui.geometry.Offset(rayPosition + size.width * 0.52f, size.height * 1.08f)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFF8BDFFF).copy(alpha = 0.025f),
                    Color.White.copy(alpha = 0.105f),
                    Color(0xFFB6E8FF).copy(alpha = 0.045f),
                    Color.Transparent
                ),
                start = rayStart,
                end = rayEnd
            )
        )
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.18f), Color.Transparent),
                start = androidx.compose.ui.geometry.Offset(rayPosition + size.width * 0.22f, 0f),
                end = androidx.compose.ui.geometry.Offset(rayPosition + size.width * 0.29f, size.height)
            )
        )
        }
    }
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun CredentialGpuOpticalLayer(
    worldLight: FloatArray,
    bitmap: android.graphics.Bitmap,
    shader: android.graphics.RuntimeShader,
    strength: Float,
    pitch: Float,
    roll: Float,
    profile: String,
    bitDepth: Int,
    columns: Int,
    raylight: Boolean,
    borderWidth: Float,
    borderHeight: Float,
    borderRadius: Float,
    modifier: Modifier
) {
    val bitmapShader = remember(bitmap) {
        android.graphics.BitmapShader(
            bitmap,
            android.graphics.Shader.TileMode.CLAMP,
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    val paint = remember(shader) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
    }
    val matrix = remember(bitmapShader) { android.graphics.Matrix() }
    val animateOptics = raylight || profile == "holographic"
    var phase by remember(shader) { mutableFloatStateOf(0f) }
    val displayRate = (androidx.compose.ui.platform.LocalView.current.display?.refreshRate ?: 60f)
        .let { if (it.isFinite() && it > 0f) it.coerceIn(30f, 120f) else 60f }
    LaunchedEffect(shader, columns, displayRate, animateOptics) {
        if (!animateOptics) return@LaunchedEffect
        var lastUpdate = 0L
        var previousFrame = 0L
        var slowFrames = 0
        var stableFrames = 0
        val targetFrameNanos = (1_000_000_000f / displayRate).toLong()
        val normalInterval = if (columns <= 24) maxOf(targetFrameNanos, 33_000_000L)
            else targetFrameNanos
        var adaptiveInterval = normalInterval
        while (true) {
            withFrameNanos { frame ->
                if (previousFrame != 0L) {
                    val frameCost = frame - previousFrame
                    if (frameCost > targetFrameNanos * 1.45f) {
                        slowFrames++
                        stableFrames = 0
                    } else if (frameCost < targetFrameNanos * 1.18f) {
                        stableFrames++
                        slowFrames = (slowFrames - 1).coerceAtLeast(0)
                    }
                    // Po kilku przeciążonych klatkach zmniejszamy częstotliwość zmian shadera.
                    if (slowFrames >= 4) {
                        adaptiveInterval = maxOf(normalInterval, 33_000_000L)
                        slowFrames = 0
                    }
                    // Powrót do pełnej płynności następuje dopiero po dłuższym stabilnym okresie.
                    if (stableFrames >= 90) {
                        adaptiveInterval = normalInterval
                        stableFrames = 0
                    }
                }
                previousFrame = frame
                if (lastUpdate == 0L || frame - lastUpdate >= adaptiveInterval) {
                    phase = (frame % 7_000_000_000L).toFloat() / 7_000_000_000f
                    lastUpdate = frame
                }
            }
        }
    }
    ComposeCanvas(
        modifier
    ) {
        val width = size.width.coerceAtLeast(1f)
        val height = size.height.coerceAtLeast(1f)
        matrix.setScale(width / bitmap.width, height / bitmap.height)
        bitmapShader.setLocalMatrix(matrix)
        shader.setInputShader("source", bitmapShader)
        shader.setFloatUniform("resolution", width, height)
        shader.setFloatUniform("mapStep", width / bitmap.width.coerceAtLeast(1), height / bitmap.height.coerceAtLeast(1))
        shader.setFloatUniform("lightDir", worldLight[0], worldLight[1], worldLight[2])
        shader.setFloatUniform("tilt", pitch / 24f, roll / 24f)
        shader.setFloatUniform("time", phase)
        shader.setFloatUniform("strength", strength.coerceIn(0f, 2.5f))
    shader.setFloatUniform("bitDepth", bitDepth.toFloat().coerceIn(4f, 8f))
        shader.setFloatUniform("borderWidth", borderWidth)
        shader.setFloatUniform("borderHeight", borderHeight)
        shader.setFloatUniform("borderRadius", borderRadius)
        shader.setFloatUniform("profile", when (profile) {
            "matte" -> 0f
            "glossy" -> 2f
            "holographic" -> 3f
            else -> 1f
        })
        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, width, height, paint)
        if (raylight) {
            val rayPosition = (phase * 1.55f - 0.25f) * width + roll * width * 0.004f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.09f), Color.Transparent),
                    start = androidx.compose.ui.geometry.Offset(rayPosition, 0f),
                    end = androidx.compose.ui.geometry.Offset(rayPosition + width * 0.42f, height)
                )
            )
        }
    }
}

@Composable
private fun CredentialSpecularLayer(
    pitch: Float,
    roll: Float,
    modifier: Modifier = Modifier
) {
    var sweep by remember { mutableFloatStateOf(0f) }
    val displayRate = (androidx.compose.ui.platform.LocalView.current.display?.refreshRate ?: 60f)
        .let { if (it.isFinite() && it > 0f) it.coerceIn(30f, 120f) else 60f }
    LaunchedEffect(displayRate) {
        var lastUpdateNanos = 0L
        var previousFrameNanos = 0L
        var slowFrames = 0
        var stableFrames = 0
        val targetFrameNanos = (1_000_000_000f / displayRate).toLong()
        val normalInterval = maxOf(targetFrameNanos, 16_000_000L)
        var adaptiveInterval = normalInterval
        while (true) {
            withFrameNanos { frameTime ->
                if (previousFrameNanos != 0L) {
                    val frameCost = frameTime - previousFrameNanos
                    if (frameCost > targetFrameNanos * 1.45f) {
                        slowFrames++
                        stableFrames = 0
                    } else if (frameCost < targetFrameNanos * 1.18f) {
                        stableFrames++
                        slowFrames = (slowFrames - 1).coerceAtLeast(0)
                    }
                    if (slowFrames >= 4) {
                        adaptiveInterval = maxOf(normalInterval, 33_000_000L)
                        slowFrames = 0
                    }
                    if (stableFrames >= 90) {
                        adaptiveInterval = normalInterval
                        stableFrames = 0
                    }
                }
                previousFrameNanos = frameTime
                if (lastUpdateNanos == 0L || frameTime - lastUpdateNanos >= adaptiveInterval) {
                    sweep = (frameTime % 6_000_000_000L).toFloat() / 6_000_000_000f
                    lastUpdateNanos = frameTime
                }
            }
        }
    }
    ComposeCanvas(
        modifier.graphicsLayer {
            // Refleks zachowuje się jak osobna, lekko wypukła tafla nad dokumentem.
            translationX = roll * 0.22f * density
            translationY = -pitch * 0.18f * density
            rotationZ = roll * 0.018f
        }
    ) {
        val diagonal = size.width * 0.72f
        val travel = (sweep * 1.8f - 0.4f) * size.width + roll * size.width * 0.006f
        val top = -size.height * 0.25f + pitch * size.height * 0.002f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.015f),
                    Color(0xFFB8E8FF).copy(alpha = 0.105f),
                    Color.White.copy(alpha = 0.035f),
                    Color.Transparent
                ),
                start = androidx.compose.ui.geometry.Offset(travel, top),
                end = androidx.compose.ui.geometry.Offset(travel + diagonal, size.height * 1.2f)
            )
        )
        // Wąski refleks o innym kącie tworzy wrażenie załamania światła.
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFFBCEBFF).copy(alpha = 0.055f),
                    Color.White.copy(alpha = 0.11f),
                    Color.Transparent
                ),
                start = androidx.compose.ui.geometry.Offset(travel + diagonal * 0.42f, 0f),
                end = androidx.compose.ui.geometry.Offset(travel + diagonal * 0.58f, size.height)
            )
        )
    }
}

@Composable
private fun CredentialCastShadowLayer(
    worldLight: FloatArray,
    pitch: Float,
    roll: Float,
    depth: Float,
    centerX: Float,
    centerY: Float,
    widthFraction: Float,
    heightFraction: Float,
    receiverDepth: Float = 0f,
    silhouette: android.graphics.Bitmap? = null
) {
    val shadowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = android.graphics.PorterDuffColorFilter(android.graphics.Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN)
        }
    }
    val shadowBounds = remember { android.graphics.RectF() }
    val separation = (depth - receiverDepth).coerceIn(0f, 1f)
    if (!separation.isFinite() || separation <= 0f ||
        worldLight.size < 3 || worldLight.any { !it.isFinite() } || worldLight[2] <= 0.05f ||
        !widthFraction.isFinite() || !heightFraction.isFinite() ||
        widthFraction <= 0f || heightFraction <= 0f ||
        !centerX.isFinite() || !centerY.isFinite()) return
    ComposeCanvas(
        Modifier.fillMaxSize().graphicsLayer {
            // Cień ma własną płaszczyznę: jego przesunięcie jest większe
            // niż przesunięcie powierzchni, która go rzuca.
            translationX = roll * receiverDepth * 0.30f * density
            translationY = -pitch * receiverDepth * 0.26f * density
        }
    ) {
        val lightHeight = worldLight[2].coerceAtLeast(0.15f)
        val tiltX = (-worldLight[0] / lightHeight).coerceIn(-4f, 4f)
        val tiltY = (-worldLight[1] / lightHeight).coerceIn(-4f, 4f)
        val shadowWidth = size.width * widthFraction
        val shadowHeight = size.height * heightFraction
        val castX = size.width * tiltX * 0.025f * separation
        val castY = size.height * tiltY * 0.025f * separation
        val center = androidx.compose.ui.geometry.Offset(
            size.width * centerX + castX,
            size.height * centerY + castY
        )
        if (silhouette != null) {
            val canvas = drawContext.canvas.nativeCanvas
            val paint = shadowPaint
            paint.alpha = (90f * separation).toInt().coerceIn(0, 255)
            val ratio = silhouette.width.toFloat() / silhouette.height.coerceAtLeast(1)
            val w = minOf(shadowWidth, shadowHeight * ratio)
            val h = minOf(shadowHeight, shadowWidth / ratio)
            // A bounded multi-tap penumbra works on hardware and software canvases.
            val spread = maxOf(0.5f, minOf(w, h) * separation * 0.045f)
            val opacity = paint.alpha
            paint.alpha = (opacity * 0.12f).toInt()
            for (dy in -1..1) for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val x = center.x + dx * spread
                val y = center.y + dy * spread
                shadowBounds.set(x-w/2f, y-h/2f, x+w/2f, y+h/2f)
                canvas.drawBitmap(silhouette, null, shadowBounds, paint)
            }
            paint.alpha = (opacity * 0.65f).toInt()
            shadowBounds.set(center.x-w/2f, center.y-h/2f, center.x+w/2f, center.y+h/2f)
            canvas.drawBitmap(silhouette, null, shadowBounds, paint)
            return@ComposeCanvas
        }
        val blurRadius = (maxOf(shadowWidth, shadowHeight) * (0.42f + 0.30f * separation)).coerceAtLeast(0.5f)
        // Szeroki, miękki półcień oraz węższy cień kontaktowy dają wrażenie
        // uniesienia warstwy nad podłożem bez twardych, sztucznych krawędzi.
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.19f * separation),
                    Color.Black.copy(alpha = 0.075f * separation),
                    Color.Transparent
                ),
                center = center,
                radius = blurRadius
            ),
            topLeft = androidx.compose.ui.geometry.Offset(
                center.x - shadowWidth * 0.58f,
                center.y - shadowHeight * 0.48f
            ),
            size = androidx.compose.ui.geometry.Size(shadowWidth * 1.16f, shadowHeight * 0.96f)
        )
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.12f * separation),
                    Color.Transparent
                ),
                center = androidx.compose.ui.geometry.Offset(center.x, center.y + shadowHeight * 0.08f),
                radius = blurRadius * 0.42f
            ),
            topLeft = androidx.compose.ui.geometry.Offset(
                center.x - shadowWidth * 0.46f,
                center.y - shadowHeight * 0.34f
            ),
            size = androidx.compose.ui.geometry.Size(shadowWidth * 0.92f, shadowHeight * 0.68f)
        )
    }
}

@Composable
private fun rememberHologramFrame(assetId: String, enabled: Boolean): android.graphics.Bitmap? {
    val context = LocalContext.current
    val movie = remember(context, assetId) {
        runCatching {
            val bytes = DocumentBrandStore.fileBytes(context, assetId) ?: return@runCatching null
            Movie.decodeStream(java.io.ByteArrayInputStream(bytes))
        }.getOrNull()
    }
    var frame by remember(movie, enabled) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(movie, enabled) {
        if (movie == null || !enabled) return@LaunchedEffect
        val scale = minOf(1f, 256f / maxOf(movie.width(), movie.height(), 1))
        val width = (movie.width() * scale).toInt().coerceAtLeast(1)
        val height = (movie.height() * scale).toInt().coerceAtLeast(1)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        var lastBucket = -1L
        while (true) {
            withFrameNanos { nanos ->
                val bucket = nanos / 66_666_667L
                if (bucket != lastBucket) {
                    lastBucket = bucket
                    movie.setTime(((nanos / 1_000_000L) % movie.duration().coerceAtLeast(1)).toInt())
                    val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bitmap)
                    canvas.scale(scale, scale)
                    movie.draw(canvas, 0f, 0f, framePaint)
                    frame = bitmap
                }
            }
        }
    }
    return frame
}

internal fun formatIsoDateInput(input: String): String {
    // Keep special values such as "bezterminowo" intact; format numeric date entry only.
    if (input.any { !it.isDigit() && it !in setOf('-', '/', '.') && !it.isWhitespace() }) return input
    val digits = input.filter(Char::isDigit).take(8)
    return buildString {
        append(digits.take(4))
        if (digits.length >= 4) append('-')
        if (digits.length > 4) append(digits.drop(4).take(2))
        if (digits.length >= 6) append('-')
        if (digits.length > 6) append(digits.drop(6))
    }
}

internal fun isIsoDateField(fieldKey: String, label: String, placeholder: String = ""): Boolean {
    val key = fieldKey.lowercase()
    val caption = label.trim().lowercase()
    val hint = placeholder.trim().lowercase()
    return hint.startsWith("yyyy-mm-dd") || hint.startsWith("dd-mm-rrrr") ||
        caption.contains("data ") || caption.startsWith("data") ||
        caption.startsWith("date ") || caption.contains(" date") || caption.endsWith("date") ||
        key.contains("date") || key.contains("birth") || key.contains("expiry") ||
        key.contains("validto") || key.contains("validuntil") ||
        key.contains("issuedate") || key.contains("startdate") || key.contains("enddate")
}

internal fun isoDateInputPlaceholder(placeholder: String): String =
    if (placeholder.contains("bezterminowo", ignoreCase = true)) "RRRR-MM-DD / bezterminowo"
    else "RRRR-MM-DD"

@Composable
internal fun DocumentFieldEditor(
    documentKey: String,
    fieldKey: String,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    settingsState: androidx.compose.runtime.MutableState<LegitimacyPreviewSettings>,
    placeholder: String = "Wpisz dane",
    minLines: Int = 1,
    maxLines: Int = 1
) {
    val settings = settingsState.value
    val selectedSide = credentialFieldSide(
        fieldKey, settings.visibleFieldsConfigured, settings.visibleFields, settings.fieldSides
    )
    val context = LocalContext.current
    val compactLayout = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600

    fun updateSide(target: String) {
        val current = settingsState.value
        val updated = current.copy(
            fieldSides = current.fieldSides + (fieldKey to target),
            visibleFields = if (target == CREDENTIAL_FIELD_HIDDEN)
                current.visibleFields - fieldKey else current.visibleFields + fieldKey,
            visibleFieldsConfigured = true
        )
        LegitimacyPreviewSettingsStore.save(context, documentKey, updated)
        settingsState.value = updated
    }

    @Composable
    fun SideSelector() {
        Row(
            modifier = if (compactLayout) Modifier.fillMaxWidth()
                else Modifier.widthIn(min = 216.dp, max = 246.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                CREDENTIAL_FIELD_HIDDEN to "Brak",
                CREDENTIAL_FIELD_FRONT to "Awers",
                CREDENTIAL_FIELD_BACK to "Rewers"
            ).forEach { (target, caption) ->
                Row(
                    modifier = Modifier.weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { updateSide(target) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    androidx.compose.material3.RadioButton(
                        selected = selectedSide == target,
                        onClick = { updateSide(target) },
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    if (compactLayout) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { updated ->
                    onValueChange(if (isIsoDateField(fieldKey, label, placeholder)) formatIsoDateInput(updated) else updated)
                },
                label = { Text(label) },
                placeholder = { Text(if (isIsoDateField(fieldKey, label, placeholder)) isoDateInputPlaceholder(placeholder) else placeholder) },
                modifier = Modifier.fillMaxWidth(),
                minLines = minLines,
                maxLines = maxLines
            )
            SideSelector()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { updated ->
                    onValueChange(if (isIsoDateField(fieldKey, label, placeholder)) formatIsoDateInput(updated) else updated)
                },
                label = { Text(label) },
                placeholder = { Text(if (isIsoDateField(fieldKey, label, placeholder)) isoDateInputPlaceholder(placeholder) else placeholder) },
                modifier = Modifier.weight(1f),
                minLines = minLines,
                maxLines = maxLines
            )
            SideSelector()
        }
    }
}
@Composable
internal fun CredentialCardSides(
    documentKey: String,
    title: String,
    subtitle: String,
    holderName: String,
    fields: List<Triple<String, String, String>>,
    settings: LegitimacyPreviewSettings,
    photo: Bitmap? = null,
    fallbackBackgroundRes: Int = R.drawable.tlo_legitymacji_szare,
    assetRevision: Int = 0,
    validity: Boolean? = null
) {
    val presentationMode = loadDefaultDocumentPresentationMode(LocalContext.current)
    if (presentationMode != DocumentPresentationMode.LEGITIMACY) {
        when (presentationMode) {
            DocumentPresentationMode.CERTIFICATE -> DocumentCertificatePreview(
                documentKey, title, subtitle, holderName, fields, validity
            )
            DocumentPresentationMode.CSV -> DocumentCsvPreview(title, fields)
            DocumentPresentationMode.LEGITIMACY -> Unit
        }
        return
    }
    val (frontFields, reverseFields) = splitCredentialFieldsForSides(
        fields, settings.orientation, settings.visibleFieldsConfigured,
        settings.visibleFields, settings.fieldSides
    )
    if (!settings.showCard) {
        Text("Podgląd legitymacji jest wyłączony.", color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        return
    }
    UnifiedCredentialCard(
        documentKey = documentKey,
        title = title,
        subtitle = subtitle,
        holderName = holderName,
        fields = frontFields,
        settings = settings,
        photo = photo,
        fallbackBackgroundRes = fallbackBackgroundRes,
        assetRevision = assetRevision,
        validity = validity
    )
    if (settings.showReverse && reverseFields.isNotEmpty()) {
        UnifiedCredentialCard(
            documentKey = "${documentKey}_reverse",
            title = "${title} — REWERS",
            subtitle = "Dalsze dane dokumentu",
            holderName = holderName,
            fields = reverseFields,
            settings = settings.copy(showPhoto = false, showFlag = false, showCrest = false,
                showLogo = false, showHologram = false),
            fallbackBackgroundRes = fallbackBackgroundRes,
            assetRevision = assetRevision,
            validity = validity
        )
    }
}

@Composable
internal fun CredentialTemplatePreview(
    documentKey: String,
    settings: LegitimacyPreviewSettings,
    assetRevision: Int = 0,
    values: Map<String, String>? = null
) {
    val title = if (documentKey == GLOBAL_LEGITIMACY_APPEARANCE_KEY) "Wspólny wzór legitymacji"
        else documentBrandTargets.firstOrNull { it.first == documentKey }?.second ?: "Dokument"
    val allOptions = credentialFieldOptions(documentKey)
    val activeLoyaltyCount = if (documentKey == "loyalty_cards") {
        val storedCount = values?.get("loyaltyCardCount")?.toIntOrNull()
        storedCount?.coerceIn(1, 25) ?: (1..25).lastOrNull { number ->
            listOf("Store", "Program", "Number", "LocalId", "Barcode", "Qr", "Status")
                .any { suffix -> values?.get("loyalty$number$suffix").orEmpty().isNotBlank() }
        } ?: 1
    } else 25
    val options = if (documentKey == "loyalty_cards") allOptions.filter { (key, _) ->
        val cardNumber = Regex("^loyalty(\\d+)(Store|Program|Number|LocalId|Barcode|Qr|Status)$")
            .matchEntire(key)?.groupValues?.getOrNull(1)?.toIntOrNull()
        cardNumber == null || cardNumber <= activeLoyaltyCount
    } else allOptions
    val selectedCardFields = options.map { (key, label) ->
        Triple(key, label, values?.get(key).orEmpty().ifBlank { "—" })
    }
    val (frontFields, reverseFields) = splitCredentialFieldsForSides(
        selectedCardFields, settings.orientation, settings.visibleFieldsConfigured, settings.visibleFields, settings.fieldSides
    )
    val loyaltyHolder = if (documentKey == "loyalty_cards") {
        values?.get("loyalty1Store").orEmpty().ifBlank { values?.get("loyalty1Program").orEmpty() }
    } else ""
    val holderName = loyaltyHolder.ifBlank {
        values?.get("studentNames").orEmpty().ifBlank {
            values?.get("passportHolderNames").orEmpty().ifBlank {
                values?.get("disabilityPersonName").orEmpty().ifBlank {
                    listOf(values?.get("firstNames").orEmpty(), values?.get("lastName").orEmpty())
                        .filter { it.isNotBlank() }.joinToString(" ").ifBlank { "IMIĘ I NAZWISKO" }
                }
            }
        }
    }
    val photo = remember(values?.get("photo")) {
        runCatching {
            val encoded = values?.get("photo").orEmpty()
            if (encoded.isBlank()) null else {
                val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrNull()
    }
    if (settings.showCard) {
        UnifiedCredentialCard(
            documentKey = documentKey,
            title = title,
            subtitle = "",
            holderName = holderName,
            fields = frontFields,
            settings = settings,
            photo = photo,
            assetRevision = assetRevision,
            validity = values?.let { credentialValidityForDocument(documentKey, it) } ?: true
        )
        if (settings.showReverse && reverseFields.isNotEmpty()) {
            UnifiedCredentialCard(
                documentKey = "${documentKey}_reverse",
                title = "${title} — REWERS",
                subtitle = "Dalsze dane dokumentu",
                holderName = holderName,
                fields = reverseFields,
                settings = settings.copy(showPhoto = false, showFlag = false, showCrest = false, showLogo = false, showHologram = false),
                assetRevision = assetRevision,
                validity = values?.let { credentialValidityForDocument(documentKey, it) } ?: true
            )
        }
    } else {
        Text("Podgląd legitymacji jest wyłączony.", color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun LegitimacyReverseSide(title: String, issuer: String, number: String, validity: String, orientation: String = "PIONOWA") {
    val payload = remember(title, issuer, number, validity) {
        "OWD|${title.take(80)}|${number.take(48)}|${validity.take(32)}"
    }
    val qrBitmap = remember(payload) {
        runCatching {
            val hints = mapOf<EncodeHintType, Any>(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 240, 240, hints)
            Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).also { bitmap ->
                for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
            }
        }.getOrNull()
    }
    Card(
        modifier = Modifier.fillMaxWidth().aspectRatio(if (orientation == "POZIOMA") 1.586f else 0.70f),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("REWERS", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            Text(title, fontWeight = FontWeight.SemiBold)
            HorizontalDivider()
            Text("Wystawca: ${issuer.ifBlank { "Nie wskazano" }}")
            Text("Numer dokumentu: ${number.ifBlank { "—" }}")
            Text("Termin ważności: ${validity.ifBlank { "Nie określono" }}")
            Spacer(Modifier.weight(1f))
            if (qrBitmap != null) {
                Image(qrBitmap.asImageBitmap(), contentDescription = "Kod QR rewersu",
                    modifier = Modifier.size(168.dp).align(Alignment.CenterHorizontally))
            }
        }
    }
}


@Composable
internal fun CredentialAppearanceDefaultsScreen(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("‹  Powrót do zakładki Więcej", color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 6.dp))
        Text("Wspólny wygląd legitymacji", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Text("Jeden wspólny wzór obowiązuje wszystkie legitymacje. Tutaj ustawiasz orientację, rozmieszczenie i kolejność warstw, widoczność, rozmiar, obrót, typografię oraz wspólne grafiki: godło, flagę, logo i tło. Każdy element można rozwinąć do edycji albo usunąć; nowe warstwy dodajesz przyciskiem Dodaj element graficzny.",
            style = MaterialTheme.typography.bodySmall)
        CredentialAppearancePreset(GLOBAL_LEGITIMACY_APPEARANCE_KEY, "Wspólny wzór wszystkich legitymacji")
    }
}

@Composable
private fun CredentialAppearancePreset(documentKey: String, title: String) {
    val state = rememberLegitimacyPreviewSettings(documentKey)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            LegitimacyPreviewSettingsPanel(
                documentKey = documentKey,
                settings = state.value,
                onChange = { state.value = it },
                assetSelectionOnly = documentKey != GLOBAL_LEGITIMACY_APPEARANCE_KEY
            )
        }
    }
}
