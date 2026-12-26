// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

internal const val FOREIGN_PRESCRIPTION_ID = "foreign_prescription"
private const val FPR_RECORD_ID = "foreign-prescription-single"

/** Stable Polish labels for the prescription PDF. */
internal fun foreignPrescriptionPolishLabel(key: String): String? = mapOf(
    "patientName" to "Pełne imię i nazwisko pacjenta",
    "patientAddress" to "Adres pacjenta",
    "medicineInn" to "Nazwa powszechnie stosowana (INN)",
    "medicineBrand" to "Nazwa handlowa (jeżeli przepisano)",
    "medicineForm" to "Postać farmaceutyczna",
    "medicineStrength" to "Dawka",
    "medicineQuantity" to "Ilość",
    "medicineDosage" to "Dawkowanie i sposób stosowania",
    "issueDate" to "Data wystawienia",
    "prescriberName" to "Pełne imię i nazwisko osoby przepisującej",
    "prescriberQualifications" to "Tytuł zawodowy / kwalifikacje",
    "prescriberSpecialty" to "Specjalizacja",
    "prescriberPractice" to "Nazwa praktyki / placówki",
    "prescriberContact" to "Dane kontaktowe wystawcy",
    "prescriberAddress" to "Adres wystawcy / praktyki",
    "prescriberCountry" to "Państwo wystawienia",
    "prescriberRegister" to "Numer prawa wykonywania zawodu / numer w rejestrze"
)[key]

private val foreignPrescriptionFields = listOf(
    Triple("patientName", "Patient full name", "Full name as shown on identity document"),
    Triple("patientAddress", "Patient address", "Street, house number, postal code, city, country"),
    Triple("medicineInn", "International nonproprietary name (INN)", "Active substance"),
    Triple("medicineBrand", "Brand name (if prescribed)", "Optional trade name"),
    Triple("medicineForm", "Pharmaceutical form", "e.g. tablet, capsule, solution"),
    Triple("medicineStrength", "Strength", "e.g. 500 mg"),
    Triple("medicineQuantity", "Quantity", "Number of units / packages"),
    Triple("medicineDosage", "Dosage and directions", "Dose, route, frequency and duration"),
    Triple("issueDate", "Date of issue", "YYYY-MM-DD"),
    Triple("prescriberName", "Prescriber's full name", ""),
    Triple("prescriberQualifications", "Professional title / qualifications", "e.g. medical doctor"),
    Triple("prescriberSpecialty", "Medical specialty", "Specialty as stated in the professional register"),
    Triple("prescriberPractice", "Practice / institution name", "Name of the clinic or medical institution"),
    Triple("prescriberContact", "Prescriber's email or phone with international prefix", ""),
    Triple("prescriberAddress", "Prescriber / practice address (optional)", "Optional full postal address"),
    Triple("prescriberCountry", "Country of issue", ""),
    Triple("prescriberRegister", "Professional register / licence number", "e.g. CRM and state in Brazil")
)

private val foreignPrescriptionLocalizedLabels = mapOf(
    "pt" to mapOf(
        "patientName" to "Nome completo do paciente",
        "patientAddress" to "Endereço do paciente",
        "medicineInn" to "Denominação comum internacional (DCI)",
        "medicineBrand" to "Nome comercial (se prescrito)",
        "medicineForm" to "Forma farmacêutica",
        "medicineStrength" to "Dosagem (concentração)",
        "medicineQuantity" to "Quantidade",
        "medicineDosage" to "Posologia e modo de administração",
        "issueDate" to "Data de emissão",
        "prescriberName" to "Nome completo do prescritor",
        "prescriberQualifications" to "Título profissional / qualificações",
        "prescriberSpecialty" to "Especialidade médica",
        "prescriberPractice" to "Nome do consultório / instituição",
        "prescriberContact" to "E-mail ou telefone do prescritor com indicativo internacional",
        "prescriberAddress" to "Endereço do prescritor / consultório (opcional)",
        "prescriberCountry" to "País de emissão",
        "prescriberRegister" to "Número de inscrição profissional / licença"
    ),
    "de" to mapOf(
        "patientName" to "Vollständiger Name des Patienten",
        "patientAddress" to "Anschrift des Patienten",
        "medicineInn" to "Internationaler Freiname (INN)",
        "medicineBrand" to "Handelsname (falls verordnet)",
        "medicineForm" to "Darreichungsform",
        "medicineStrength" to "Wirkstärke",
        "medicineQuantity" to "Menge",
        "medicineDosage" to "Dosierung und Anwendung",
        "issueDate" to "Ausstellungsdatum",
        "prescriberName" to "Vollständiger Name der verschreibenden Person",
        "prescriberQualifications" to "Berufsbezeichnung / Qualifikationen",
        "prescriberSpecialty" to "Fachgebiet",
        "prescriberPractice" to "Name der Praxis / Einrichtung",
        "prescriberContact" to "E-Mail oder Telefonnummer mit internationaler Vorwahl",
        "prescriberAddress" to "Anschrift der verschreibenden Person / Praxis (optional)",
        "prescriberCountry" to "Ausstellungsland",
        "prescriberRegister" to "Berufsregister- / Zulassungsnummer"
    ),
    "fr" to mapOf(
        "patientName" to "Nom complet du patient",
        "patientAddress" to "Adresse du patient",
        "medicineInn" to "Dénomination commune internationale (DCI)",
        "medicineBrand" to "Nom commercial (si prescrit)",
        "medicineForm" to "Forme pharmaceutique",
        "medicineStrength" to "Dosage",
        "medicineQuantity" to "Quantité",
        "medicineDosage" to "Posologie et mode d’administration",
        "issueDate" to "Date de délivrance de l’ordonnance",
        "prescriberName" to "Nom complet du prescripteur",
        "prescriberQualifications" to "Titre professionnel / qualifications",
        "prescriberSpecialty" to "Spécialité médicale",
        "prescriberPractice" to "Nom du cabinet / établissement",
        "prescriberContact" to "Courriel ou téléphone du prescripteur avec indicatif international",
        "prescriberAddress" to "Adresse du prescripteur / cabinet (facultatif)",
        "prescriberCountry" to "Pays d’émission",
        "prescriberRegister" to "Numéro d’inscription professionnelle / autorisation"
    ),
    "es" to mapOf(
        "patientName" to "Nombre completo del paciente",
        "patientAddress" to "Dirección del paciente",
        "medicineInn" to "Denominación común internacional (DCI)",
        "medicineBrand" to "Nombre comercial (si se prescribe)",
        "medicineForm" to "Forma farmacéutica",
        "medicineStrength" to "Concentración",
        "medicineQuantity" to "Cantidad",
        "medicineDosage" to "Posología y modo de administración",
        "issueDate" to "Fecha de emisión",
        "prescriberName" to "Nombre completo del prescriptor",
        "prescriberQualifications" to "Título profesional / cualificaciones",
        "prescriberSpecialty" to "Especialidad médica",
        "prescriberPractice" to "Nombre de la consulta / institución",
        "prescriberContact" to "Correo electrónico o teléfono del prescriptor con prefijo internacional",
        "prescriberAddress" to "Dirección del prescriptor / consulta (opcional)",
        "prescriberCountry" to "País de emisión",
        "prescriberRegister" to "Número de colegiación / licencia profesional"
    ),
    "it" to mapOf(
        "patientName" to "Nome e cognome del paziente",
        "patientAddress" to "Indirizzo del paziente",
        "medicineInn" to "Denominazione comune internazionale (DCI)",
        "medicineBrand" to "Nome commerciale (se prescritto)",
        "medicineForm" to "Forma farmaceutica",
        "medicineStrength" to "Dosaggio",
        "medicineQuantity" to "Quantità",
        "medicineDosage" to "Posologia e modalità di somministrazione",
        "issueDate" to "Data di emissione",
        "prescriberName" to "Nome e cognome del prescrittore",
        "prescriberQualifications" to "Titolo professionale / qualifiche",
        "prescriberSpecialty" to "Specializzazione medica",
        "prescriberPractice" to "Nome dello studio / struttura",
        "prescriberContact" to "E-mail o telefono del prescrittore con prefisso internazionale",
        "prescriberAddress" to "Indirizzo del prescrittore / studio (facoltativo)",
        "prescriberCountry" to "Paese di emissione",
        "prescriberRegister" to "Numero di iscrizione all’albo / abilitazione"
    ),
    "nl" to mapOf(
        "patientName" to "Volledige naam van de patiënt",
        "patientAddress" to "Adres van de patiënt",
        "medicineInn" to "Internationale generieke naam (INN)",
        "medicineBrand" to "Merknaam (indien voorgeschreven)",
        "medicineForm" to "Farmaceutische vorm",
        "medicineStrength" to "Sterkte",
        "medicineQuantity" to "Hoeveelheid",
        "medicineDosage" to "Dosering en gebruiksaanwijzing",
        "issueDate" to "Datum van afgifte",
        "prescriberName" to "Volledige naam van de voorschrijver",
        "prescriberQualifications" to "Beroepstitel / kwalificaties",
        "prescriberSpecialty" to "Medisch specialisme",
        "prescriberPractice" to "Naam van de praktijk / instelling",
        "prescriberContact" to "E-mailadres of telefoonnummer van de voorschrijver met internationaal netnummer",
        "prescriberAddress" to "Adres van de voorschrijver / praktijk (optioneel)",
        "prescriberCountry" to "Land van afgifte",
        "prescriberRegister" to "Beroepsregistratie- / vergunningsnummer"
    ),
    "sv" to mapOf(
        "patientName" to "Patientens fullständiga namn",
        "patientAddress" to "Patientens adress",
        "medicineInn" to "Internationellt generiskt namn (INN)",
        "medicineBrand" to "Handelsnamn (om förskrivet)",
        "medicineForm" to "Läkemedelsform",
        "medicineStrength" to "Styrka",
        "medicineQuantity" to "Mängd",
        "medicineDosage" to "Dosering och användningsanvisningar",
        "issueDate" to "Utfärdandedatum",
        "prescriberName" to "Förskrivarens fullständiga namn",
        "prescriberQualifications" to "Yrkestitel / kvalifikationer",
        "prescriberSpecialty" to "Medicinsk specialitet",
        "prescriberPractice" to "Mottagningens / institutionens namn",
        "prescriberContact" to "Förskrivarens e-post eller telefonnummer med landskod",
        "prescriberAddress" to "Förskrivarens / mottagningens adress (valfritt)",
        "prescriberCountry" to "Utfärdandeland",
        "prescriberRegister" to "Yrkesregistrerings- / legitimationsnummer"
    ),
    "ro" to mapOf(
        "patientName" to "Numele complet al pacientului",
        "patientAddress" to "Adresa pacientului",
        "medicineInn" to "Denumirea comună internațională (DCI)",
        "medicineBrand" to "Denumirea comercială (dacă este prescrisă)",
        "medicineForm" to "Forma farmaceutică",
        "medicineStrength" to "Concentrația",
        "medicineQuantity" to "Cantitatea",
        "medicineDosage" to "Posologia și modul de administrare",
        "issueDate" to "Data emiterii",
        "prescriberName" to "Numele complet al prescriptorului",
        "prescriberQualifications" to "Titlul profesional / calificările",
        "prescriberSpecialty" to "Specialitatea medicală",
        "prescriberPractice" to "Denumirea cabinetului / instituției",
        "prescriberContact" to "E-mailul sau telefonul prescriptorului cu prefix internațional",
        "prescriberAddress" to "Adresa prescriptorului / cabinetului (opțional)",
        "prescriberCountry" to "Țara emiterii",
        "prescriberRegister" to "Numărul de înregistrare profesională / autorizație"
    ),
    "bg" to mapOf(
        "patientName" to "Пълно име на пациента",
        "patientAddress" to "Адрес на пациента",
        "medicineInn" to "Международно непатентно наименование (INN)",
        "medicineBrand" to "Търговско наименование (ако е предписано)",
        "medicineForm" to "Лекарствена форма",
        "medicineStrength" to "Количество на активното вещество в дозова единица",
        "medicineQuantity" to "Количество",
        "medicineDosage" to "Дозировка и начин на приложение",
        "issueDate" to "Дата на издаване",
        "prescriberName" to "Пълно име на предписващото лице",
        "prescriberQualifications" to "Професионална титла / квалификация",
        "prescriberSpecialty" to "Медицинска специалност",
        "prescriberPractice" to "Наименование на практиката / лечебното заведение",
        "prescriberContact" to "Имейл или телефон на предписващото лице с международен код",
        "prescriberAddress" to "Адрес на предписващото лице / практиката (незадължително)",
        "prescriberCountry" to "Държава на издаване",
        "prescriberRegister" to "Номер в професионалния регистър / лиценз"
    ),
    "he" to mapOf(
        "patientName" to "שם מלא של המטופל",
        "patientAddress" to "כתובת המטופל",
        "medicineInn" to "שם גנרי בינלאומי (INN)",
        "medicineBrand" to "שם מסחרי (אם נרשם)",
        "medicineForm" to "צורת התרופה",
        "medicineStrength" to "חוזק התרופה",
        "medicineQuantity" to "כמות",
        "medicineDosage" to "מינון והוראות שימוש",
        "issueDate" to "תאריך הנפקה",
        "prescriberName" to "שם מלא של רושם המרשם",
        "prescriberQualifications" to "תואר מקצועי / הכשרה",
        "prescriberSpecialty" to "התמחות רפואית",
        "prescriberPractice" to "שם המרפאה / המוסד",
        "prescriberContact" to "דוא״ל או טלפון של רושם המרשם עם קידומת בינלאומית",
        "prescriberAddress" to "כתובת רושם המרשם / המרפאה (רשות)",
        "prescriberCountry" to "מדינת ההנפקה",
        "prescriberRegister" to "מספר רישום מקצועי / רישיון"
    )
)

internal fun foreignPrescriptionLabel(key: String, language: String): String? {
    val code = language.trim().substringBefore('-').lowercase(java.util.Locale.ROOT)
    return when (code) {
        "pl" -> foreignPrescriptionPolishLabel(key)
        else -> foreignPrescriptionLocalizedLabels[code]?.get(key)
            ?: foreignPrescriptionFields.firstOrNull { it.first == key }?.second
    }
}

internal val foreignPrescriptionRequiredFieldKeys = listOf(
    "patientName", "patientAddress", "medicineForm", "medicineStrength", "medicineQuantity",
    "issueDate", "prescriberName", "prescriberQualifications", "prescriberContact"
)

internal fun missingForeignPrescriptionFields(values: Map<String, String>): List<String> = buildList {
    foreignPrescriptionRequiredFieldKeys.forEach { key ->
        val value = values["fpr_$key"].orEmpty()
        if (if (key == "prescriberContact") !isValidForeignPrescriptionContact(value) else value.isBlank()) add(key)
    }
    // § 15 accepts the common (international) name OR the trade name.
    if (values["fpr_medicineInn"].isNullOrBlank() && values["fpr_medicineBrand"].isNullOrBlank()) {
        add("medicineInn")
    }
}

internal fun isValidForeignPrescriptionContact(value: String): Boolean {
    val contact = value.trim()
    if (contact.isBlank()) return false
    if (Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(contact)) return true
    val normalizedPhone = contact.replace(Regex("[\\s().-]"), "")
    return Regex("^\\+[1-9]\\d{6,14}$").matches(normalizedPhone)
}

internal fun isValidForeignPrescriptionIssueDate(value: String): Boolean = runCatching {
    val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).apply { isLenient = false }
    val parsed = format.parse(value)
    parsed != null && format.format(parsed) == value
}.getOrDefault(false)

@Composable
internal fun ForeignPrescriptionEditorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val loaded = remember(context) { runCatching { InternationalMedicalCertificateRecords.load(context, FPR_RECORD_ID) }.getOrDefault(emptyMap()) }
    val values = remember { mutableStateMapOf<String, String>().apply { putAll(loaded) } }
    val translations = remember {
        mutableStateMapOf<String, String>().apply {
            runCatching { JSONObject(values["fpr_translations"].orEmpty()) }.getOrNull()?.let { json ->
                val keys = json.keys()
                while (keys.hasNext()) { val key = keys.next(); if (!key.contains("|label:")) put(key, json.optString(key)) }
            }
        }
    }
    val doctors = remember(context) { runCatching { MedicalDoctorDirectory.list(context) }.getOrDefault(emptyList()) }
    var selectedDoctorId by remember { mutableStateOf(values["fpr_selected_doctor"].orEmpty()) }
    var doctorMenu by remember { mutableStateOf(false) }
    var sourceLanguage by remember { mutableStateOf(values["fpr_source_language"] ?: "pt") }
    var targetLanguage by remember { mutableStateOf(values["fpr_target_language"] ?: "pl") }
    var sourceMenu by remember { mutableStateOf(false) }
    var targetMenu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var showLegalInfo by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var pendingPdf by remember { mutableStateOf<ByteArray?>(null) }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val bytes = pendingPdf
        if (uri != null && bytes != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Nie można zapisać pliku PDF.")
        }.onSuccess { message = "Zapisano PDF." }.onFailure { message = it.message ?: "Błąd eksportu PDF." }
        pendingPdf = null
    }
    val languages = MedicalCertificateLanguages.supported
    val selectedDoctor = doctors.firstOrNull { it.id == selectedDoctorId }
    val missing = missingForeignPrescriptionFields(values)
    val validDate = isValidForeignPrescriptionIssueDate(values["fpr_issueDate"].orEmpty())

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("‹ Powrót do dokumentów", color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 6.dp))
        Text("Recepta zagraniczna", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Recepta wystawiana poza UE/EFTA, przeznaczona do okazania w polskiej aptece. Dane oryginalne i tłumaczenie są przechowywane oddzielnie.")
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dane lekarza", fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { doctorMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(selectedDoctor?.name ?: "Wybierz lekarza z katalogu")
                }
                DropdownMenu(expanded = doctorMenu, onDismissRequest = { doctorMenu = false }) {
                    doctors.forEach { doctor ->
                        DropdownMenuItem(text = { Text("${doctor.name} — ${doctor.city}") }, onClick = {
                            selectedDoctorId = doctor.id
                            values["fpr_prescriberName"] = doctor.name
                            // Do not infer a regulated professional title from the "Dr" display name.
                            // The issuer must confirm and enter the exact qualification shown on the source.
                            values["fpr_prescriberContact"] = doctor.phone
                            values["fpr_prescriberPractice"] = doctor.practice
                            values["fpr_prescriberAddress"] = doctor.address
                            values["fpr_prescriberCountry"] = doctor.country
                            values["fpr_prescriberRegister"] = listOf(doctor.register, doctor.license).filter { it.isNotBlank() }.joinToString(" — ")
                            doctorMenu = false
                        })
                    }
                }
                Text("Po wybraniu lekarza dane są kopiowane do formularza i pozostają edytowalne.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Język dokumentu", fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { sourceMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Język oryginału: " + (languages.firstOrNull { it.code == sourceLanguage }?.englishName ?: sourceLanguage))
                }
                DropdownMenu(expanded = sourceMenu, onDismissRequest = { sourceMenu = false }) {
                    languages.forEach { language -> DropdownMenuItem(text = { Text(language.englishName) }, onClick = {
                        sourceLanguage = language.code; sourceMenu = false
                    }) }
                }
                OutlinedButton(onClick = { targetMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Język tłumaczenia: " + (languages.firstOrNull { it.code == targetLanguage }?.englishName ?: targetLanguage))
                }
                DropdownMenu(expanded = targetMenu, onDismissRequest = { targetMenu = false }) {
                    languages.filter { it.code != sourceLanguage }.forEach { language -> DropdownMenuItem(
                        text = { Text(language.englishName) }, onClick = { targetLanguage = language.code; targetMenu = false }) }
                }
                Text("Automatyczne tłumaczenie działa na urządzeniu. Przed użyciem recepty lekarz sprawdza treść, a tłumaczenie nie zastępuje oryginału.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Dane pacjenta, produktu leczniczego i wystawcy", fontWeight = FontWeight.SemiBold)
        foreignPrescriptionFields.forEach { (key, label, hint) ->
            val writeSourceField: (String) -> Unit = { values["fpr_$key"] = if (key == "issueDate") formatIsoDateInput(it) else it; translations.remove("$targetLanguage|$key") }
            RegisterFormField("fpr_$key", label, values["fpr_$key"].orEmpty(), writeSourceField)
            OutlinedTextField(
                value = values["fpr_$key"].orEmpty(),
                onValueChange = writeSourceField,
                label = { Text(foreignPrescriptionLabel(key, sourceLanguage) ?: label) }, placeholder = { if (hint.isNotBlank() && sourceLanguage == "en") Text(hint) },
                modifier = Modifier.fillMaxWidth(), minLines = if (key == "medicineDosage") 2 else 1
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy && sourceLanguage != targetLanguage, onClick = {
                busy = true; message = ""
                scope.launch {
                    var done = 0; var failed = 0
                    runCatching { MlKitMedicalTranslationProvider(context) }.onSuccess { provider ->
                        foreignPrescriptionFields.forEach { (key, label, _) ->
                            val source = values["fpr_$key"].orEmpty()
                            if (source.isNotBlank()) {
                                runCatching { provider.translate(source, sourceLanguage, targetLanguage).trim() }
                                    .onSuccess { translated -> if (isValidMedicalCertificateValueTranslation(source, translated, label)) {
                                        translations["$targetLanguage|$key"] = translated; done++
                                    } else failed++ }.onFailure { failed++ }
                            }
                        }
                    }.onFailure { failed++ }
                    busy = false
                    message = "Przetłumaczono pól: $done; błędy lub brak danych: $failed. Sprawdź każde tłumaczenie."
                }
            }) { Text(if (busy) "Tłumaczenie…" else "Przetłumacz automatycznie") }
            OutlinedButton(onClick = { showLegalInfo = true }) { Text("Wymogi prawne") }
        }
        if (translations.keys.any { it.startsWith("$targetLanguage|") }) {
            Text("Tłumaczenie — edytowalne", fontWeight = FontWeight.SemiBold)
            foreignPrescriptionFields.forEach { (key, label, _) ->
                val valueKey = "$targetLanguage|$key"
                if (translations.containsKey(valueKey)) {
                    RegisterFormField(valueKey, "Tłumaczenie ($targetLanguage) $label", translations[valueKey].orEmpty()) {
                        translations[valueKey] = it
                    }
                    OutlinedTextField(value = translations[valueKey].orEmpty(),
                        onValueChange = { translations[valueKey] = it }, label = {
                            Text(foreignPrescriptionLabel(key, targetLanguage) ?: label)
                        }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        if (missing.isNotEmpty()) Text("Brak wymaganych pól: " + missing.joinToString { key ->
            if (key == "medicineInn") "medicineInn lub medicineBrand" else key
        }, color = MaterialTheme.colorScheme.error)
        if (!validDate) Text("Data wystawienia musi mieć prawidłowy format RRRR-MM-DD.", color = MaterialTheme.colorScheme.error)
        if (!isValidForeignPrescriptionContact(values["fpr_prescriberContact"].orEmpty())) {
            Text("Kontakt wystawcy musi być adresem e-mail lub numerem telefonu z prefiksem międzynarodowym.", color = MaterialTheme.colorScheme.error)
        }
        Text("Recepta zagraniczna spoza UE/EFTA jest realizowana w Polsce za pełną odpłatnością. Wydanie leku zależy również od polskich ograniczeń dotyczących danego produktu i oceny farmaceuty.", style = MaterialTheme.typography.bodySmall)
        Button(enabled = missing.isEmpty() && validDate && !busy, onClick = {
            val data = values.toMutableMap().apply {
                put("fpr_source_language", sourceLanguage)
                put("fpr_target_language", targetLanguage)
                put("fpr_selected_doctor", selectedDoctorId)
                val json = JSONObject(); translations.forEach { (k, v) -> json.put(k, v) }
                put("fpr_translations", json.toString())
            }
            runCatching { InternationalMedicalCertificateRecords.save(context, FPR_RECORD_ID, data) }
                .onSuccess { message = "Zapisano receptę." }
                .onFailure { message = it.message ?: "Nie udało się zapisać recepty." }
        }, modifier = Modifier.fillMaxWidth()) { Text("Zapisz receptę") }
        Button(enabled = missing.isEmpty() && validDate && !busy, onClick = {
            val pdfFields = foreignPrescriptionFields.map { (key, label, _) ->
                val sourceLabel = foreignPrescriptionLabel(key, sourceLanguage) ?: label
                MedicalCertificatePdfField(sourceLabel, values["fpr_$key"].orEmpty(),
                    foreignPrescriptionLabel(key, targetLanguage) ?: label,
                    translations["$targetLanguage|$key"].orEmpty())
            }
            pendingPdf = createBilingualMedicalCertificatePdf(
                sourceLanguage = sourceLanguage,
                targetLanguage = targetLanguage,
                fields = pdfFields,
                doctorName = values["fpr_prescriberName"].orEmpty(),
                doctorPractice = values["fpr_prescriberPractice"].orEmpty(),
                doctorAddress = listOf(values["fpr_prescriberAddress"].orEmpty(), values["fpr_prescriberCountry"].orEmpty()).filter { it.isNotBlank() }.joinToString(", "),
                doctorRegister = values["fpr_prescriberRegister"].orEmpty(),
                doctorContact = values["fpr_prescriberContact"].orEmpty(),
                doctorQualifications = values["fpr_prescriberQualifications"].orEmpty(),
                doctorSpecialty = values["fpr_prescriberSpecialty"].orEmpty(),
                sideBySideFields = true,
                documentTitle = "FOREIGN PRESCRIPTION / RECEPTA ZAGRANICZNA",
                issuerHeading = "PRESCRIBER / WYSTAWCA RECEPTY",
                signatureCaption = "Prescriber's handwritten signature (sign after printing)",
                stampCaption = "Prescriber identification / stamp details"
            )
            pdfLauncher.launch("recepta-zagraniczna.pdf")
        }, modifier = Modifier.fillMaxWidth()) { Text("Eksportuj PDF dwujęzyczny") }
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary)
    }
    if (showLegalInfo) AlertDialog(onDismissRequest = { showLegalInfo = false },
        title = { Text("Wymogi § 15 rozporządzenia w sprawie recept") },
        text = { Text("Recepta z państwa spoza UE/EFTA może być zrealizowana, jeżeli zawiera: imię i nazwisko pacjenta, adres pacjenta, nazwę powszechną (międzynarodową) albo handlową produktu, postać, moc, ilość, datę wystawienia oraz dane wystawcy: imię i nazwisko, kwalifikacje zawodowe i dane kontaktowe (e-mail lub telefon z prefiksem międzynarodowym). Wymagane jest nadrukowanie lub pieczęć danych wystawcy oraz jego własnoręczny podpis na papierowym dokumencie. Realizacja za pełną odpłatnością. Aplikacja przygotowuje formularz i PDF do podpisania; nie wystawia recepty samodzielnie ani nie składa podpisu za lekarza.") },
        confirmButton = { TextButton(onClick = { showLegalInfo = false }) { Text("Zamknij") } })
}
