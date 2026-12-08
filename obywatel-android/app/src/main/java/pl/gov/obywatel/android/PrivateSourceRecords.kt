// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val MINISTRY_RECORD_ID = "personal_ministry_bishop_record"
internal const val MIGRATION_GROUP = "służba migracyjna"
internal data class SourceRecord(val id: String, val title: String, val fields: List<String>,
    val defaults: Map<String, String> = emptyMap(), val note: String)

private val migrationFields = listOf("Imię i nazwisko", "Rodzaj i państwo dokumentu", "Rzeczywisty organ / wystawca",
    "Numer dokumentu lub sygnatura", "Data wydania", "Termin ważności / termin czynności",
    "Podstawa pobytu lub sprawy", "Oryginał / źródło do wglądu", "Uwagi")

internal val ministryRecord = SourceRecord(MINISTRY_RECORD_ID,
    "Legitymacja posługi biskupa tytularnego Kościoła pierwotnego — oświadczenie własne",
    listOf("Imię i nazwisko", "Deklarowany tytuł posługi", "Deklarowane ustanowienie", "Deklarowane natchnienie i konsekracja",
        "Przekonanie dotyczące przyjęcia przez Biskupa Rzymu", "Deklarowany zakres posługi",
        "Uwagi osobiste (opcjonalne)", "Uwagi"),
    mapOf("f1" to "Biskup tytularny Kościoła pierwotnego",
        "f2" to "Wierzę, że zostałem ustanowiony przez Ojca z Nieba.",
        "f3" to "Wierzę, że zostałem natchniony Duchem Świętym i przez to konsekrowany do posługi biskupiej.",
        "f4" to "Wyrażam przekonanie o przyjęciu przez Biskupa Rzymu z mocy prawa.",
        "f5" to "Deklarowana posługa duchowa i duszpasterska."),
    "Osobista deklaracja religijna, nie legitymacja wydana przez Stolicę Apostolską. Nie poświadcza nominacji, ważności święceń, komunii kanonicznej ani kompetencji kościelnych. W prawie kanonicznym Kościoła katolickiego nominacja i konsekracja podlegają m.in. kan. 377, 379, 1012–1014 KPK.")

internal val migrationSourceRecords = listOf(
    SourceRecord("migration_residence_card_record", "Karta pobytu — ewidencja", migrationFields, note = "Dokument tożsamości i pobytu; sprawdź okres ważności i podstawę wydania."),
    SourceRecord("migration_pdtc_record", "Polski dokument tożsamości cudzoziemca (PDTC) — ewidencja", migrationFields, note = "Nie potwierdza obywatelstwa ani nie uprawnia do przekraczania granicy."),
    SourceRecord("migration_tztc_record", "Tymczasowe zaświadczenie tożsamości cudzoziemca (TZTC) — ewidencja", migrationFields, note = "Dokument związany z postępowaniem o ochronę międzynarodową."),
    SourceRecord("migration_pdpc_record", "Polski dokument podróży dla cudzoziemca (PDPC) — ewidencja", migrationFields, note = "Sprawdź zakres i ważność dokumentu podróży."),
    SourceRecord("migration_tpdpc_record", "Tymczasowy polski dokument podróży dla cudzoziemca — ewidencja", migrationFields, note = "Dokument podróży o ograniczonym zakresie, zależnie od celu wydania."),
    SourceRecord("migration_geneva_record", "Genewski dokument podróży — ewidencja", migrationFields, note = "Dokument podróży wydawany w ustawowo określonych przypadkach."),
    SourceRecord("migration_tolerated_record", "Dokument zgody na pobyt tolerowany — ewidencja", migrationFields, note = "Ewidencja dokumentu i decyzji dotyczącej pobytu tolerowanego."),
    SourceRecord("migration_eu_registration_record", "Zaświadczenie o zarejestrowaniu pobytu obywatela UE — ewidencja", migrationFields, note = "Ewidencja rejestracji pobytu."),
    SourceRecord("migration_eu_family_record", "Karta pobytowa członka rodziny obywatela UE — ewidencja", migrationFields, note = "Ewidencja dokumentu członka rodziny."),
    SourceRecord("migration_eu_permanent_record", "Dokument potwierdzający prawo stałego pobytu obywatela UE — ewidencja", migrationFields, note = "Ewidencja dokumentu prawa stałego pobytu."),
    SourceRecord("migration_eu_family_permanent_record", "Karta stałego pobytu członka rodziny obywatela UE — ewidencja", migrationFields, note = "Ewidencja karty i podstawy wydania."),
    SourceRecord("migration_visa_record", "Wiza krajowa lub Schengen — ewidencja", migrationFields, note = "Ewidencja rzeczywistej wizy, jej zakresu i okresu ważności."),
    SourceRecord("migration_temporary_permit_record", "Zezwolenie na pobyt czasowy — ewidencja", migrationFields, note = "Ewidencja decyzji administracyjnej i okresu obowiązywania."),
    SourceRecord("migration_permanent_permit_record", "Zezwolenie na pobyt stały — ewidencja", migrationFields, note = "Ewidencja decyzji, odrębna od ważności karty pobytu."),
    SourceRecord("migration_long_term_permit_record", "Zezwolenie na pobyt rezydenta długoterminowego UE — ewidencja", migrationFields, note = "Ewidencja decyzji i dokumentu źródłowego."),
    SourceRecord("migration_refugee_record", "Decyzja o nadaniu statusu uchodźcy — ewidencja", migrationFields, note = "Ewidencja decyzji; nie zastępuje postępowania o ochronę."),
    SourceRecord("migration_subsidiary_record", "Decyzja o udzieleniu ochrony uzupełniającej — ewidencja", migrationFields, note = "Ewidencja decyzji właściwego organu."),
    SourceRecord("migration_humanitarian_record", "Zgoda na pobyt ze względów humanitarnych — ewidencja", migrationFields, note = "Ewidencja rzeczywistej decyzji."),
    SourceRecord("migration_temporary_protection_record", "Dokument dotyczący ochrony czasowej — ewidencja", migrationFields, note = "Zakres ochrony należy ustalić na podstawie aktualnych przepisów i źródła."),
    SourceRecord("migration_work_record", "Zezwolenie na pracę cudzoziemca — ewidencja", migrationFields, note = "Ewidencja podstawy wykonywania pracy, warunków i terminów; nie zastępuje tytułu pobytowego."),
    SourceRecord("migration_application_record", "Wniosek w sprawie pobytu lub ochrony — ewidencja", migrationFields, note = "Ewidencja złożonego wniosku, potwierdzenia wpływu, sygnatury i terminów."),
    SourceRecord("migration_deadline_record", "Terminy spraw migracyjnych — ewidencja", migrationFields, note = "Ewidencja zweryfikowanych terminów z pism i decyzji; nie oblicza terminów ustawowych."),
    SourceRecord("migration_stateless_identity_record", "Dokument tożsamości bezpaństwowca — ewidencja", listOf("Imię i nazwisko", "Państwo i rzeczywisty wystawca", "Rodzaj i numer dokumentu", "Data wydania", "Ważność", "Podstawa wydania", "Źródło i uwagi"), note = "Art. 27 konwencji z 1954 r. dotyczy państw stron; w Polsce art. 260–261 ustawy o cudzoziemcach przewiduje PDTC przy spełnieniu przesłanek. Brak obywatelstwa nie nadaje automatycznie prawa do dokumentu."),
    SourceRecord("migration_stateless_travel_record", "Dokument podróży bezpaństwowca — ewidencja", listOf("Imię i nazwisko", "Państwo wydania", "Rzeczywisty organ", "Numer i data", "Termin ważności", "Zakres podróży", "Źródło"), note = "Art. 28 konwencji z 1954 r. odnosi się do państw stron. W Polsce polski dokument podróży dla cudzoziemca wydawany jest zgodnie z ustawą o cudzoziemcach i właściwymi przesłankami."),
    SourceRecord("migration_stateless_declaration", "Oświadczenie własne dotyczące bezpaństwowości — ewidencja", listOf("Imię i nazwisko", "Treść oświadczenia", "Państwa wcześniejszej przynależności", "Podstawy nabycia lub utraty obywatelstwa", "Odpowiedzi właściwych organów", "Data i uwagi"), note = "Art. 1 ust. 1 konwencji z 1954 r. opisuje brak uznania za obywatela przez jakiekolwiek państwo na podstawie jego prawa. Oświadczenie nie ustanawia bezpaństwowości; dokumentuje twierdzenie osoby. Polska nie posiada odrębnej procedury nadania takiego statusu."),
    SourceRecord("migration_stateless_determination_record", "Rozstrzygnięcie dotyczące statusu bezpaństwowca — ewidencja", listOf("Imię i nazwisko", "Państwo i właściwy organ", "Rodzaj postępowania", "Numer i data rozstrzygnięcia", "Zakres i skutki", "Źródło"), note = "Ewidencja istniejącego rozstrzygnięcia państwa stosującego właściwą procedurę. W Polsce brak dedykowanej procedury ustalania statusu bezpaństwowca; fakt może mieć znaczenie w innych postępowaniach."),
    SourceRecord("migration_renunciation_application", "Wniosek o zgodę na zrzeczenie się obywatelstwa polskiego — ewidencja", listOf("Wnioskodawca", "Dotychczasowe obywatelstwo", "Uzasadnienie", "Dokument innego obywatelstwa lub przyrzeczenie jego nadania", "Wojewoda lub konsul", "Data złożenia i sygnatura", "Załączniki"), note = "Art. 34 ust. 2 i art. 137 Konstytucji RP oraz art. 46–54 ustawy o obywatelstwie polskim. Stosuje się właściwy formularz urzędowy. Wniosek nie powoduje utraty obywatelstwa."),
    SourceRecord("migration_renunciation_decision", "Postanowienie o zgodzie na zrzeczenie się obywatelstwa — ewidencja", listOf("Osoba", "Prezydent RP lub właściwy organ obcego państwa", "Numer i data rzeczywistego postanowienia", "Data skutku prawnego", "Dokument źródłowy", "Uwagi"), note = "Art. 46–47 i 51–52 ustawy o obywatelstwie polskim. Utrata następuje po uzyskaniu zgody w ustawowym terminie, a nie przez prywatne oświadczenie."),
    SourceRecord("migration_nationality_confirmation", "Potwierdzenie posiadania lub utraty obywatelstwa — ewidencja", listOf("Osoba", "Państwo", "Właściwy organ", "Numer i data decyzji", "Treść rozstrzygnięcia", "Źródło"), note = "Art. 55 i następne ustawy o obywatelstwie polskim: decyzja właściwego wojewody. Wpis nie zastępuje decyzji."),
    SourceRecord("migration_other_nationality", "Oświadczenie o nabyciu innego obywatelstwa — ewidencja", listOf("Osoba", "Państwo", "Podstawa w prawie tego państwa", "Data nabycia", "Rzeczywisty dokument nabycia", "Uwagi"), note = "Art. 15 Powszechnej deklaracji praw człowieka i art. 3 ustawy o obywatelstwie polskim. Samo oświadczenie nie nadaje obywatelstwa ani nie znosi polskiego obywatelstwa."),
    SourceRecord("migration_self_created_community", "Oświadczenie o przynależności do samodzielnie utworzonej wspólnoty — ewidencja", listOf("Osoba", "Nazwa deklarowanej wspólnoty", "Treść deklaracji", "Zasady wewnętrzne", "Data", "Uwagi"), note = "Prywatna deklaracja przynależności lub poglądów; nie jest nabyciem obywatelstwa państwowego. Samo ogłoszenie państwa ani wydanie własnego dokumentu nie ustanawia państwowości, uznania międzynarodowego ani zwolnienia z obowiązków prawnych."),
)
internal val privateSourceRecords = listOf(ministryRecord) + migrationSourceRecords
internal fun privateSourceRecord(id: String?) = privateSourceRecords.firstOrNull { it.id == id }

internal object PrivateSourceRecordStore {
    private val encrypted = EncryptedFieldMapStore("owd.private.source.records.v1", "private-source-records.enc")
    @Synchronized fun exportArchive(context: Context): String = org.json.JSONObject().apply {
        encrypted.loadStrict(context).forEach { (id, fields) -> put(id, org.json.JSONObject(fields)) }
    }.toString()
    @Synchronized fun importArchive(context: Context, raw: String) {
        val parsed = RestoreArchivePreflight.parseDocumentFields(raw)
        encrypted.save(context, parsed)
    }
    @Synchronized fun load(context: Context, record: SourceRecord): Map<String, String> =
        record.defaults + encrypted.loadStrict(context)[record.id].orEmpty()
    @Synchronized fun save(context: Context, record: SourceRecord, values: Map<String, String>) {
        require(values.keys.all { key -> record.fields.indices.any { key == "f$it" } })
        require(values.values.all { it.length <= 2048 })
        val current = encrypted.loadStrict(context)
        encrypted.save(context, current + (record.id to values))
    }
}

@Composable
internal fun PrivateSourceRecordScreen(record: SourceRecord, edit: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val schemaRecord = remember(context, record) { JsonDocumentCatalog.sourceRecord(context, record) }
    val scope = rememberCoroutineScope()
    var values by remember(record.id) { mutableStateOf<Map<String, String>?>(null) }
    var status by remember(record.id) { mutableStateOf("") }
    var busy by remember(record.id) { mutableStateOf(false) }
    LaunchedEffect(record.id) {
        try { values = withContext(Dispatchers.IO) { PrivateSourceRecordStore.load(context, schemaRecord) } }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Nie można odczytać danych. Nie zastąpiono ich pustymi." }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack, enabled = !busy) { Text("‹ Powrót") }
        Text(schemaRecord.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (record.id == MINISTRY_RECORD_ID && !edit && values != null) {
            PersonalMinistryCardPreview(values.orEmpty())
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (record.id == MINISTRY_RECORD_ID) "OŚWIADCZENIE WŁASNE"
                    else "EWIDENCJA PRYWATNA — NIE JEST DOKUMENTEM URZĘDOWYM",
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(schemaRecord.note, style = MaterialTheme.typography.bodyMedium)
                val data = values
                if (edit) CollapsibleGraphicSettingsSection("Dane dokumentu") {
                    if (data != null) schemaRecord.fields.forEachIndexed { index, label ->
                        val key = "f$index"
                        OutlinedTextField(data[key].orEmpty(), {
                            if (it.length <= 2048) values = data + (key to it)
                        }, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), enabled = !busy)
                    }
                } else if (data != null) schemaRecord.fields.forEachIndexed { index, label ->
                    val key = "f$index"
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(data[key].orEmpty().ifBlank { "Nie uzupełniono" }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (edit && values != null) Button(enabled = !busy, onClick = {
            val snapshot = values ?: return@Button
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { PrivateSourceRecordStore.save(context, schemaRecord, snapshot) }
                    status = "Zapisano dane ewidencyjne."
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { status = "Nie zapisano danych." }
                finally { busy = false }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Zapisz") }
        if (!edit) Text("Edycja: Więcej → Ustawienia → Edytuj dane dokumentów.", style = MaterialTheme.typography.bodySmall)
        if (status.isNotBlank()) Text(status)
        if (record.id != MINISTRY_RECORD_ID) Text("Źródło informacji: https://mos.cudzoziemcy.gov.pl/kategorie-informacji/dokumenty/dokumenty-info-podstawowe/\nWpis nie nadaje prawa pobytu, pracy ani podróży.", style = MaterialTheme.typography.bodySmall)
    }
}

/** A graphical summary of a personal declaration, distinct from an issued credential. */
@Composable
private fun PersonalMinistryCardPreview(values: Map<String, String>) {
    val shared = rememberLegitimacyPreviewSettings(GLOBAL_LEGITIMACY_APPEARANCE_KEY).value
    if (!shared.showCard) return
    val family = sharedDocumentPreviewFontFamily(shared.fontFamily)
    val labelScale = sharedDocumentPreviewTextScale(shared.labelScale)
    val valueScale = sharedDocumentPreviewTextScale(shared.valueScale)
    val environment = rememberPreviewMotionEnvironment()
    var requested by remember { mutableStateOf(DEFAULT_PREVIEW_MOTION_REQUESTED) }
    LaunchedEffect(environment) {
        if (environment.shouldClearRequest()) requested = false
    }
    val active = environment.isActive(requested)
    val rotation = if (active) {
        val transition = rememberInfiniteTransition(label = "personal-declaration-motion")
        transition.animateFloat(
            initialValue = -3f, targetValue = 3f,
            animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse),
            label = "personal-declaration-rotation"
        )
    } else null
    Card(
        modifier = Modifier.fillMaxWidth().aspectRatio(sharedDocumentPreviewAspectRatio(shared.orientation)).graphicsLayer {
            rotationY = rotation?.value ?: 0f
            cameraDistance = 28f * density
        },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFF34243E)),
        border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFD9C38A))
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween) {
            Text("OSOBISTA DEKLARACJA POSŁUGI", color = androidx.compose.ui.graphics.Color(0xFFF0DFAE),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                fontFamily = family, fontSize = MaterialTheme.typography.labelMedium.fontSize * labelScale)
            Text(values["f0"].orEmpty().ifBlank { "Imię i nazwisko" },
                color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.titleLarge, fontFamily = family,
                fontSize = MaterialTheme.typography.titleLarge.fontSize * valueScale, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(values["f1"].orEmpty(), color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.bodyMedium, fontFamily = family,
                fontSize = MaterialTheme.typography.bodyMedium.fontSize * valueScale, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text("Oświadczenie własne • bez poświadczenia wystawcy",
                color = androidx.compose.ui.graphics.Color(0xFFF0DFAE),
                style = MaterialTheme.typography.labelSmall)
        }
    }
    PreviewMotionControls(
        animationEnabled = active,
        sensorActive = false,
        onToggle = { if (environment.allowed) requested = !requested },
        motionAllowed = environment.allowed,
        modifier = Modifier.fillMaxWidth()
    )
}
