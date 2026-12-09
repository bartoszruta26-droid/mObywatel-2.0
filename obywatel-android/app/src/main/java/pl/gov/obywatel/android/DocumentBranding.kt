// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.graphics.Bitmap
import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.EncodeHintType
import com.google.zxing.BarcodeFormat
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.util.Xml
import java.io.ByteArrayInputStream
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class BrandAsset(
    val id: String, val owner: String, val kind: String, val label: String, val file: String,
    val rights: String = "", val version: Int = 1, val createdAt: Long = 0L, val mimeType: String = ""
)
internal data class BrandAssignment(val documentType: String, val kind: String, val assetId: String)

internal val documentBrandTargets = (listOf(
    "identity" to "Dowód tożsamości",
    "passport" to "Paszport",
    "parliament" to "Legitymacja poselska",
    "training" to "Legitymacja uczestnika kursu",
    "student" to "Legitymacja ucznia / studenta",
    "church" to "Dokumenty i legitymacje kościelne",
    "church_bishop" to "Godność biskupia",
    "church_archbishop" to "Godność arcybiskupia",
    "church_cardinal" to "Godność kardynalska",
    "church_abbot" to "Godność opacka",
    "church_minister" to "Posługa / urząd kościelny",
    "church_missionary" to "Posługa misyjna",
    "professional" to "Dokumenty kwalifikacji zawodowych",
    "professional_medical" to "Godność / kwalifikacja medyczna",
    "professional_education" to "Godność / kwalifikacja edukacyjna",
    "professional_therapeutic" to "Godność / kwalifikacja terapeutyczna",
    "professional_other" to "Pozostałe godności zawodowe",
    "organization_foundation" to "Fundacja",
    "organization_church" to "Kościół / wspólnota",
    "organization_company" to "Przedsiębiorstwo / osoba prawna",
    "organization_association" to "Stowarzyszenie / organizacja społeczna",
    "family" to "Dokumenty rodowe",
    "entity" to "Dokumenty organizacji i podmiotów",
    "business" to "Dokumenty firmowe i przedsiębiorstwa",
    "registry" to "Odpisy i dokumenty rejestrowe",
    "signed_pdf" to "Dokumenty PDF i podpisy",
    "imported" to "Dokumenty własne — pliki",
    "loyalty_cards" to "Karty lojalnościowe",
    "official" to "Pozostałe dokumenty urzędowe",
    "birth_extract" to "Akt urodzenia",
    "marriage_extract" to "Akt małżeństwa",
    "death_extract" to "Odpis aktu zgonu",
    "large_family" to "Karta Dużej Rodziny",
    "blood_donor" to "Legitymacja Honorowego Dawcy Krwi",
    "disability_card" to "Legitymacja osoby z niepełnosprawnością",
    "international_medical_certificate" to "International Medical Certificate",
    "vehicle_registration" to "Dowód rejestracyjny pojazdu",
    "insurance_vehicle" to "Ubezpieczenie OC pojazdu",
    "insurance_professional" to "Ubezpieczenie OC zawodowe",
    "insurance_private" to "Ubezpieczenie OC w życiu prywatnym",
    "insurance_business" to "Ubezpieczenie OC działalności",
    "criminal_record" to "Zaświadczenie o niekaralności",
    "mission_travel" to "Dokument podróży służbowej / misyjnej",
    "ehic" to "Europejska Karta Ubezpieczenia Zdrowotnego",
    "eu_education" to "Zaświadczenie o zgodności kwalifikacji z UE",
    "profile" to "Dane osobowe i zdjęcie profilowe",
    "disability" to "Orzeczenia i zaświadczenia",
    "loyalty" to "Karty lojalnościowe",
    "bank_accounts" to "Konta bankowe",
    "children" to "Dokumentacja dzieci",
    "vaccines" to "Karta szczepień",
    "civil" to "Dokumenty cywilne",
    "military_book" to "Książeczka wojskowa",
    "martial_arts" to "Legitymacja sztuk walki",
    "shooting_sport" to "Legitymacja strzelecka i sportowa",
    "archery" to "Legitymacja łucznicza",
    "tactical_training" to "Certyfikat szkolenia taktycznego",
    "survival_training" to "Certyfikat surwiwalu i ratownictwa terenowego",
    "security_guard" to "Legitymacja i kwalifikacje ochroniarskie",
    "defense_training" to "Dokument szkolenia obronnego",
    "historical_reenactment" to "Legitymacja rekonstruktora historycznego",
    "reenactment_qualification" to "Certyfikat kwalifikacji rekonstruktora",
    "reenactment_event" to "Karta uczestnictwa w wydarzeniu historycznym",
    "vatican_passport_ordinary" to "Paszport zwykły Państwa Watykańskiego",
    "holy_see_passport_diplomatic" to "Paszport dyplomatyczny Stolicy Apostolskiej",
    "holy_see_passport_service" to "Paszport służbowy Stolicy Apostolskiej",
    "holy_see_passport_temporary_service" to "Tymczasowy paszport służbowy Stolicy Apostolskiej",
    "vatican_citizenship_certificate" to "Zaświadczenie o obywatelstwie watykańskim",
    "ecclesiastical_baptism_certificate" to "Kościelny dokument chrztu — parafia / diecezja",
    "ecclesiastical_marriage_certificate" to "Kościelny dokument małżeństwa — parafia / diecezja",
    "ecclesiastical_death_certificate" to "Kościelny dokument zgonu — parafia / diecezja",
    "canonical_status_certificate" to "Zaświadczenie o stanie kanonicznym",
    "clerical_ordination_certificate" to "Dokument święceń / ordynacji — właściwa diecezja",
    "apostolic_nunciature_credential" to "Dokument akredytacji / poświadczenia nuncjatury apostolskiej",
    "icvp" to "Międzynarodowa Książeczka Szczepień — ICVP",
    "medical_summary" to "Międzynarodowa karta informacji medycznej",
    "allergy_card" to "Międzynarodowa karta alergii",
    "medication_card" to "Międzynarodowa karta leków",
    "fit_to_travel" to "Zaświadczenie Fit to Travel",
    "fit_to_fly" to "Zaświadczenie Fit to Fly",
    "rehabilitation_report" to "Międzynarodowy raport rehabilitacyjny",
    "functional_report" to "Międzynarodowy raport funkcjonalny",
    "disability_opinion" to "Opinia medyczna o niepełnosprawności",
    "eu_parking_card" to "Europejska karta parkingowa — ewidencja",
    "prc" to "Certyfikat tymczasowo zastępujący EKUZ",
    "s1" to "Dokument S1 — ewidencja",
    "s2" to "Dokument S2 / E112 — ewidencja",
    "s3" to "Dokument S3 — ewidencja",
    "da1" to "Dokument DA1 / E123 — ewidencja",
    "cross_border_prescription" to "Recepta transgraniczna",
    "refund_claim" to "Wniosek o refundację kosztów leczenia za granicą",
    "a1" to "Dokument A1 — ewidencja",
    "u1" to "Dokument U1 — ewidencja",
    "u2" to "Dokument U2 — ewidencja",
    "epc" to "Europejska Legitymacja Zawodowa — EPC",
    "good_standing" to "Zaświadczenie Good Standing",
    "professional_status" to "Zaświadczenie o statusie zawodowym",
    "qualification_recognition" to "Uznanie kwalifikacji / specjalizacji",
    "diploma" to "Dyplom / kwalifikacja — ewidencja",
    "education_certificate" to "Świadectwo / potwierdzenie wykształcenia",
    "diploma_supplement" to "Suplement do dyplomu — ewidencja",
    "birth_certificate" to "Zagraniczny akt / odpis urodzenia",
    "marriage_certificate" to "Zagraniczny akt / odpis małżeństwa",
    "death_certificate" to "Zagraniczny akt / odpis zgonu",
    "marital_status" to "Zaświadczenie o stanie cywilnym",
    "capacity_to_marry" to "Zaświadczenie o zdolności do zawarcia małżeństwa",
    "residence_certificate" to "Zaświadczenie o miejscu zamieszkania / pobytu",
    "citizenship_certificate" to "Zaświadczenie o obywatelstwie",
    "life_certificate" to "Zaświadczenie o pozostawaniu przy życiu",
    "criminal_record_foreign" to "Zagraniczne zaświadczenie o niekaralności",
    "divorce_decree" to "Orzeczenie rozwodowe / separacyjne — ewidencja",
    "adoption_certificate" to "Dokument adopcyjny — ewidencja",
    "parentage_certificate" to "Dokument dotyczący pochodzenia dziecka — ewidencja",
    "international_driving_permit" to "Międzynarodowe prawo jazdy — ewidencja",
    "travel_document" to "Dokument podróży — ewidencja",
    "residence_card" to "Karta pobytu — ewidencja",
    "passport_record" to "Paszport / dokument tożsamości — ewidencja"
) + churchGraphicDocumentTargets() + familyEntityGraphicDocumentTargets() +
    officialGraphicDocumentTargets()).distinctBy { it.first }

internal fun documentBrandAssetParentGroup(kind: String): String = when (kind.trim()) {
    "Herb", "Godło", "Logo" -> "Herby / godła / logo"
    "Flaga" -> "Flagi"
    "Tło wektorowe", "Grafika wektorowa tła kafelków", "Tło graficzne", "Tło dokumentu", "Tło kafelka" -> "Tła"
    "Ikona", "Ikona wektorowa", "Ikona wektorowa kafelka" -> "Ikony"
    else -> "Pozostałe zasoby"
}

internal fun documentBrandAssetSubgroup(kind: String): String = when (kind.trim()) {
    "Herb" -> "Herby"
    "Godło" -> "Godła"
    "Logo" -> "Logo"
    "Flaga" -> "Flagi"
    "Tło wektorowe", "Grafika wektorowa tła kafelków" -> "Tła wektorowe"
    "Tło graficzne", "Tło dokumentu", "Tło kafelka" -> "Tła graficzne"
    "Ikona", "Ikona wektorowa", "Ikona wektorowa kafelka" -> "Ikony"
    else -> kind
}

internal fun isWhiteTintedIconAssetKind(kind: String): Boolean =
    kind.trim().contains("ikona", ignoreCase = true) ||
        kind.trim().contains("piktogram", ignoreCase = true)

internal object DocumentBrandStore {
    private const val ALIAS = "document_brand_assets_aes"
    private const val INDEX = "document-brand-assets.enc"
    private const val ASSIGNMENTS_INDEX = "document-brand-assignments.enc"
    private const val MAX_IMAGE = 12 * 1024 * 1024
    private const val MAX_ARCHIVE_BYTES = 64 * 1024 * 1024
    private const val MAX_ARCHIVE_ASSET_BYTES = 48L * 1024 * 1024
    private const val MAX_ARCHIVE_ASSETS = 256
    private const val MAX_ARCHIVE_ASSIGNMENTS = 1024
    private val kinds = listOf(
        "Pieczęć graficzna (własna)", "Podpis wektorowy (tekst)",
        "Ikona wektorowa", "Ikona wektorowa kafelka", "Ikona", "Tło wektorowe", "Tło graficzne",
        "Grafika wektorowa tła kafelków", "Animowany hologram", "Tło dokumentu", "Tło kafelka",
        "Herb", "Godło", "Logo", "Symbol", "Pozostałe", "Pieczęć", "Wzór podpisu odręcznego", "Certyfikat", "Flaga",
        "Załącznik tekstowy", "Załącznik", "Fotografia", "Znak wodny",
        "Grafika hologramu / zabezpieczenia"
    )
    private val imageKinds = setOf(
        "Ikona wektorowa", "Ikona wektorowa kafelka", "Ikona", "Tło wektorowe", "Tło graficzne",
        "Grafika wektorowa tła kafelków", "Animowany hologram", "Tło dokumentu", "Tło kafelka",
        "Herb", "Godło", "Logo", "Symbol", "Pozostałe", "Pieczęć", "Pieczęć graficzna (własna)", "Wzór podpisu odręcznego", "Podpis wektorowy (tekst)", "Flaga", "Fotografia",
        "Znak wodny", "Grafika hologramu / zabezpieczenia"
    )
    fun assetKinds() = kinds

    private fun normalizeAssetKind(raw: String): String {
        val value = raw.trim()
        kinds.firstOrNull { it.equals(value, ignoreCase = true) }?.let { return it }
        val alias = when (value.lowercase(Locale.ROOT)) {
            "svg", "grafika svg", "grafika wektorowa", "logo lub emblemat",
            "emblemat", "znak instytucji publicznej", "znak instytucji", "logotyp" -> "Logo"
            "podpis odręczny", "wzór podpisu" -> "Wzór podpisu odręcznego"
            "tło", "background", "tło graficzne", "grafika tła" -> "Tło graficzne"
            "tło wektorowe", "wektorowe tło" -> "Tło wektorowe"
            "godlo", "godło / emblemat" -> "Godło"
            "heraldyka", "herb/godło" -> "Herb"
            "flagi", "flag" -> "Flaga"
            else -> null
        }
        return alias ?: throw IllegalArgumentException(
            "Nieznany rodzaj zasobu '$value'. Wybierz jedną z kategorii: ${kinds.joinToString(", ")}."
        )
    }
    private fun dir(context: Context) = File(context.noBackupFilesDir, "document-brand-assets").apply { mkdirs() }
    private fun atomicRead(file: File): ByteArray =
        android.util.AtomicFile(file).openRead().use { it.readBytes() }

    private fun atomicWrite(file: File, bytes: ByteArray) {
        val atomic = android.util.AtomicFile(file)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (failure: Throwable) {
            atomic.failWrite(output)
            throw failure
        }
    }
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(android.security.keystore.KeyGenParameterSpec.Builder(ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }
    private fun crypt(bytes: ByteArray, encrypt: Boolean): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        if (encrypt) { cipher.init(Cipher.ENCRYPT_MODE, key()); return cipher.iv + cipher.doFinal(bytes) }
        require(bytes.size > 28)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return cipher.doFinal(bytes.copyOfRange(12, bytes.size))
    }
    // Duże pliki rastrowe (>= 100 kB) z drawable traktujemy jako tła dokumentów.
    // Zestaw jest jawny, ponieważ Android nie udostępnia rozmiaru źródłowego PNG przez R.drawable.
    private val largeBackgroundDrawableNames = setOf(
        "a_clean_vector_flat_gradient_illustration_asset_sh",
        "a_clean_vector_flat_illustration_asset_sheet_for_a",
        "a_clean_vector_illustration_asset_sheet_on_a_pale",
        "a_clean_vector_style_logo_image_on_a_transparent_c",
        "a_large_organized_graphic_asset_sheet_for_a_polis",
        "art_01_karta_rodowa_jasna",
        "art_02_legitymacja_zawodowa",
        "art_02_paszport_rodowy_jasny",
        "art_03_certyfikat_ukonczenia_kursu",
        "art_03_orzeczenie_rodowe_jasne",
        "art_03_orzeczenie_rodowe_o_niepelnosprawnosci",
        "art_04_zaswiadczenie",
        "art_05_karta_pacjenta",
        "art_06_przynaleznosc_rodowa_organizacyjna",
        "bg_document_civic_identity",
        "bg_document_disability_certificate",
        "bg_document_missionary_pdm",
        "bg_document_vaccination_booklet",
        "doc_01_dowod_tozsamosci_obywatelski",
        "doc_01_karta_rodowa_jasna",
        "doc_02_legitymacja_zawodowa",
        "doc_02_orzeczenie_niepelnosprawnosc_niebieskie",
        "doc_02_paszport_rodowy_jasny",
        "doc_03_certyfikat_ukonczenia_kursu",
        "doc_03_misjonarstwo_pdm_pum",
        "doc_03_orzeczenie_rodowe_jasne",
        "doc_03_orzeczenie_rodowe_o_niepelnosprawnosci",
        "doc_04_ksiazeczka_szczepien",
        "doc_04_zaswiadczenie",
        "doc_05_karta_pacjenta",
        "doc_06_przynaleznosc_rodowa_organizacyjna",
        "documents_identity_card",
        "file_000000000480820ab196baceb9149967",
        "file_000000007db0820a9085e7c796d4701a",
        "file_000000007f3c820a942cfb69396276d6",
        "file_00000000818c8210b6fe5da7d5c5f9f1",
        "file_000000009c9881f4815513656695564d",
        "file_00000000a704820a841a6bda2c3223cb",
        "file_00000000c0f081f5990d08be15bbf139",
        "file_00000000e92482108cb3b56796451794",
        "file_00000000f5b0820a9499b70ab02da04b",
        "file_00000000d588820a9b141a8f2f8df7c5",
        "tlo_pionowe_oryginal",
        "tlo_poziome_oryginal",
        "tlo_znak_wodny_pionowe",
        "tlo_znak_wodny_poziome",
        "header_main_banner",
        "header_poland_banner",
        "karta_rodowa_jasna",
        "legitymacja_zawodowa",
        "navigation_mountain_landscape",
        "orzeczenie_rodowe_jasne",
        "orzeczenie_rodowe_o_niepelnosprawnosci",
        "paszport_rodowy_jasny",
        "tlo_legitymacji_brazowe",
        "tlo_legitymacji_niebieskie",
        "tlo_legitymacji_szare",
        "tlo_legitymacji_zielone",
        "two_logo_assets_on_a_transparent_checkerboard_back"
    )
    private val opaqueBackgroundLabels = mapOf(
        "file_00000000f5b0820a9499b70ab02da04b" to "Tło dowodu tożsamości",
        "file_00000000d588820a9b141a8f2f8df7c5" to "Tło legitymacji kościelnej — godło biskupie",
        "tlo_pionowe_oryginal" to "Tło dokumentu — układ pionowy",
        "tlo_poziome_oryginal" to "Tło dokumentu — układ poziomy",
        "tlo_znak_wodny_pionowe" to "Tło dokumentu — znak wodny pionowy",
        "tlo_znak_wodny_poziome" to "Tło dokumentu — znak wodny poziomy",
        "file_000000000480820ab196baceb9149967" to "Tło dokumentu — grafika 01",
        "file_000000007db0820a9085e7c796d4701a" to "Tło dokumentu — grafika 02",
        "file_000000007f3c820a942cfb69396276d6" to "Tło dokumentu — grafika 03",
        "file_00000000818c8210b6fe5da7d5c5f9f1" to "Tło dokumentu — grafika 04",
        "file_000000009c9881f4815513656695564d" to "Tło dokumentu — grafika 05",
        "file_00000000a704820a841a6bda2c3223cb" to "Tło dokumentu — grafika 06",
        "file_00000000c0f081f5990d08be15bbf139" to "Tło dokumentu — grafika 07",
        "file_00000000e92482108cb3b56796451794" to "Tło dokumentu — grafika 08"
    )
    private val generatedDrawableAssets: List<BrandAsset> by lazy {
        R.drawable::class.java.fields.mapNotNull { field ->
            runCatching {
                val name = field.name
                val lower = name.lowercase(Locale.ROOT)
                val kind = when {
                    name.startsWith("tile_watermark_") -> "Grafika wektorowa tła kafelków"
                    name.startsWith("tile_ic_") || name.startsWith("mob_") || name.startsWith("service_") -> "Ikona wektorowa kafelka"
                    name == "file_00000000db3c820aa85356eab8c60f10" -> "Animowany hologram"
                    "hologram" in lower -> "Grafika hologramu / zabezpieczenia"
                    name in setOf(
                        "file_00000000532082108d561dcd2385f8f9",
                        "file_0000000077d4820aa3b7115d85ab9a7d",
                        "file_000000008f308246bca605513033d0ea",
                        "file_00000000a074820a9361a6e3226f2341",
                        "a_clean_vector_style_emblem_on_a_transparent_backg"
                    ) -> "Godło"
                    name in largeBackgroundDrawableNames -> "Tło dokumentu"
                    "flag" in lower || "flaga" in lower -> "Flaga"
                    "seal" in lower || "stamp" in lower || "piecz" in lower -> "Pieczęć"
                    lower.startsWith("bg_") || "background" in lower || "tlo_" in lower ||
                        lower.startsWith("doc_") || lower.startsWith("art_") ||
                        lower.startsWith("karta_") || lower.startsWith("orzeczenie_") ||
                        lower.startsWith("paszport_rodowy") || "legitymacja" in lower -> "Tło dokumentu"
                    "herald" in lower || "coat_of_arms" in lower || "herb" in lower -> "Herb"
                    "eagle" in lower || "emblem" in lower || "godlo" in lower -> "Godło"
                    "logo" in lower -> "Logo"
                    lower.startsWith("lib_ic_") || lower.startsWith("ic_") || lower.startsWith("icon_") -> "Ikona wektorowa"
                    lower.startsWith("mob_") -> "Ikona"
                    else -> "Ikona"
                }
                field.getInt(null)
                BrandAsset(
                    id = "builtin_drawable_$name",
                    owner = "Zasoby aplikacji",
                    kind = kind,
                    label = opaqueBackgroundLabels[name] ?: name.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    file = "resource:$name"
                )
            }.getOrNull()
        }
    }
    private val builtInAssets = listOf(
        BrandAsset(
            "builtin_holy_see_emblem_vatican_va", "Stolica Apostolska", "Godło",
            "Emblemat Stolicy Apostolskiej — grafika publikowana przez Vatican.va",
            "builtin:institutions/holy-see-emblem-vatican-va.svg",
            rights = """{"owner":"Stolica Apostolska","sourceUrl":"https://commons.wikimedia.org/wiki/File:Emblem_of_the_Holy_See_(vatican.va).svg","rightsBasis":"Wikimedia Commons wskazuje CC0-1.0; plik opublikowany na Vatican.va. Odrębny znak od herbu Państwa Watykańskiego.","verifiedBy":"Metadane źródła i licencji zapisane w katalogu zasobów 2026-11-16","permittedKinds":[]}"""
        ),
        BrandAsset(
            "builtin_flag_poland_official_layout", "Zasoby aplikacji", "Flaga",
            "Flaga państwowa Rzeczypospolitej Polskiej — układ ustawowy",
            "builtin:institutions/poland-national-flag.svg",
            rights = """{"owner":"Rzeczpospolita Polska","sourceUrl":"https://dziennikustaw.gov.pl/D2025000029901.pdf","rightsBasis":"Ustawa z 31 stycznia 1980 r. o godle, barwach i hymnie RP oraz o pieczęciach państwowych, tekst jednolity Dz.U. 2025 poz. 299, art. 4–6 i załącznik nr 3; art. 5 ust. 2 dopuszcza używanie barw RP z zachowaniem szacunku.","authorizationReference":"Dz.U. 2025 poz. 299 — załącznik nr 3; cyfrowa wersja wektorowa układu flagi, czerwony sRGB jest przybliżeniem","verifiedBy":"Weryfikacja źródła prawnego w audycie projektu 2026-11-16","version":"1","effectiveFrom":"2026-11-16","permittedKinds":["Flaga"]}"""
        ),
        BrandAsset(
            "builtin_flag_european_union_official_layout", "Zasoby aplikacji", "Flaga",
            "Flaga Unii Europejskiej — oficjalny układ 12 gwiazd",
            "builtin:institutions/european-union-flag.svg",
            rights = """{"owner":"Unia Europejska","sourceUrl":"https://european-union.europa.eu/principles-countries-history/symbols/european-flag_en","rightsBasis":"Oficjalna reprodukcja flagi UE i geometria opublikowana na portalu Unii Europejskiej; nie jest to logo Komisji Europejskiej ani znak programu finansowania.","authorizationReference":"Oficjalna strona EU Flag — sekcja Download the European flag; SVG opublikowany 9 kwietnia 2026 r.","verifiedBy":"Weryfikacja źródła urzędowego w audycie projektu 2026-11-16","version":"1","effectiveFrom":"2026-11-16","permittedKinds":["Flaga"]}"""
        ),
        BrandAsset(
            "builtin_flag_vatican_city_specification", "Zasoby aplikacji", "Flaga",
            "Flaga Państwa Watykańskiego — układ i symbole według opisu urzędowego",
            "builtin:institutions/vatican-city-flag.svg",
            rights = """{"owner":"Państwo Watykańskie","sourceUrl":"https://press.vatican.va/roman_curia/secretariat_state/documents/insigne/sp_ss_scv_stemma-bandiera-sigillo_en.html","rightsBasis":"Autorska, uproszczona ilustracja wektorowa oparta na oficjalnym opisie flagi Państwa Watykańskiego; nie jest oficjalnym plikiem master ani odwzorowaniem urzędowej pieczęci.","authorizationReference":"Oficjalna dokumentacja Sekretariatu Stanu — Flag, Coat of Arms and Seal; przed użyciem w dokumencie organu należy zastąpić zatwierdzonym plikiem źródłowym.","verifiedBy":"Weryfikacja opisu urzędowego w audycie projektu 2026-11-16","version":"1","effectiveFrom":"2026-11-16","permittedKinds":["Flaga"]}"""
        ),
        BrandAsset(
            "builtin_vatican_state_coat_of_arms_2023", "Państwo Watykańskie", "Herb",
            "Herb Państwa Watykańskiego — wzór według ustawy zasadniczej 2023",
            "builtin:institutions/vatican-city-state-coat-of-arms-2023.svg",
            rights = """{"owner":"Państwo Watykańskie","sourceUrl":"https://press.vatican.va/roman_curia/secretariat_state/documents/insigne/sp_ss_scv_stemma-bandiera-sigillo_en.html","rightsBasis":"Autorska uproszczona ilustracja wektorowa oparta na opisie heraldycznym i wzorze herbu Państwa Watykańskiego; oficjalny wzór prawny znajduje się w załączniku B ustawy zasadniczej. Plik nie jest urzędowym masterem.","authorizationReference":"Ustawa zasadnicza Państwa Watykańskiego 2023, art. 23 ust. 2 i załącznik B; ilustracja referencyjna: https://commons.wikimedia.org/wiki/File:Coat_of_arms_of_Vatican_City_(2023%E2%80%93present).svg","verifiedBy":"Weryfikacja opisu i źródeł w audycie projektu 2026-11-16","version":"1","effectiveFrom":"2026-11-16","permittedKinds":[]}"""
        ),
        BrandAsset(
            "builtin_holy_see_emblem_reference", "Stolica Apostolska", "Godło",
            "Emblemat Stolicy Apostolskiej — referencja heraldyczna",
            "builtin:institutions/holy-see-emblem-heraldic-reference.svg",
            rights = """{"owner":"Stolica Apostolska","sourceUrl":"https://press.vatican.va/roman_curia/secretariat_state/documents/insigne/sp_ss_scv_stemma-bandiera-sigillo_en.html","rightsBasis":"Autorski schemat heraldyczny oparty na opisie urzędowym. Oficjalny emblemat jest zgłoszony do WIPO; ten plik nie jest oficjalną reprodukcją i nie jest dopuszczony do użycia w dokumentach.","authorizationReference":"Oficjalna strona Sekretariatu Stanu — informacja o zgłoszeniu emblematu do WIPO w 1996 r.","verifiedBy":"Weryfikacja źródła urzędowego w audycie projektu 2026-11-16","version":"1","effectiveFrom":"2026-11-16","permittedKinds":[]}"""
        ),
        BrandAsset(
            "builtin_pope_leo_xiv_coat_of_arms_reference", "Papież Leon XIV", "Herb",
            "Herb papieża Leona XIV — schemat według oficjalnego blazonu",
            "builtin:institutions/pope-leo-xiv-coat-of-arms-reference.svg",
            rights = """{"owner":"Papież Leon XIV","sourceUrl":"https://press.vatican.va/content/salastampa/en/bollettino/pubblico/2025/05/14/250514b.html","rightsBasis":"Autorska uproszczona ilustracja heraldyczna opracowana na podstawie oficjalnego opisu herbu opublikowanego przez Biuro Prasowe Stolicy Apostolskiej. Nie jest oficjalnym plikiem wzorcowym ani znakiem do użycia bez zgody.","authorizationReference":"Biuro Prasowe Stolicy Apostolskiej, The coat of arms of Pope Leo XIV: Explanation, 14.05.2025","verifiedBy":"Porównanie elementów z oficjalnym blazonem w audycie projektu 2026-11-16","version":"1","effectiveFrom":"2026-11-16","permittedKinds":[]}"""
        ),
        BrandAsset(
            "builtin_holy_roman_church_historical_banner", "Kościół Rzymski — symbol historyczny", "Flaga",
            "Chorągiew Kościoła Rzymskiego — rekonstrukcja historyczna",
            "builtin:institutions/banner-holy-roman-church-historical.svg",
            rights = """{"owner":"Dziedzictwo historyczne Kościoła Rzymskiego","sourceUrl":"https://www.vaticanstate.va/en/state-and-government/general-informations/flag.html","rightsBasis":"Autorska rekonstrukcja historyczna na podstawie opisu chorągwi w oficjalnym serwisie Państwa Watykańskiego: karmazynowe pole, gwiazdy, skrzyżowane klucze i pawilon. Nie jest faksymile archiwalnym ani współczesną flagą państwową.","authorizationReference":"Oficjalny opis historyczny chorągwi Kościoła Rzymskiego, pontyfikat Bonifacego VIII","verifiedBy":"Weryfikacja opisu historycznego w audycie projektu 2026-11-16","version":"1","effectiveFrom":"2026-11-16","permittedKinds":[]}"""
        ),
        BrandAsset("builtin_hologram_mandala", "Zasoby aplikacji", "Animowany hologram", "Mandala holograficzna — animowana", "builtin:mandala_hologram.gif.b64", rights = "Grafika autorska wygenerowana dla aplikacji"),
        BrandAsset("builtin_polish_emblem", "Zasoby aplikacji", "Godło", "Godło Polski — grafika zasobów aplikacji", "resource:institutions_eagle_emblem"),
        BrandAsset("builtin_ciechomscy", "Katalog heraldyczny", "Herb", "Ciechomscy — wąż i jabłko", "builtin:heraldry/ciechomscy-wez-jablko.svg"),
        BrandAsset("builtin_rodu_dab", "Katalog heraldyczny", "Herb", "Herb rodowy — dąb", "builtin:heraldry/herb-rodu-klasyczny.svg"),
        BrandAsset("builtin_rodu_lilia", "Katalog heraldyczny", "Herb", "Herb rodowy — lilia", "builtin:heraldry/herb-rodu-lilia.svg"),
        BrandAsset("builtin_biskupi", "Katalog heraldyczny", "Herb", "Herb biskupi", "builtin:heraldry/herb-biskupi.svg"),
        BrandAsset("builtin_biskupi_pelny", "Katalog heraldyczny", "Herb", "Herb biskupi — pełny", "builtin:heraldry/herb-biskupi-pelny.svg"),
        BrandAsset("builtin_tarcza_biskupia", "Katalog heraldyczny", "Herb", "Tarcza herbu biskupiego", "builtin:heraldry/tarcza-herbu-biskupiego.svg"),
        BrandAsset("builtin_arcybiskupi", "Katalog heraldyczny", "Herb", "Herb arcybiskupi", "builtin:heraldry/herb-arcybiskupi.svg"),
        BrandAsset("builtin_kardynalski", "Katalog heraldyczny", "Herb", "Herb kardynalski", "builtin:heraldry/herb-kardynalski.svg"),
        BrandAsset("builtin_opacki", "Katalog heraldyczny", "Herb", "Herb opacki", "builtin:heraldry/herb-opacki.svg"),
        BrandAsset("builtin_rycerski", "Katalog heraldyczny", "Herb", "Herb rycerski", "builtin:heraldry/herb-rycerski.svg"),
        BrandAsset("builtin_medyczny", "Katalog heraldyczny", "Logo", "Znak medyczny", "builtin:heraldry/herb-medyczny.svg"),
        BrandAsset("builtin_naukowy", "Katalog heraldyczny", "Logo", "Znak naukowy", "builtin:heraldry/herb-naukowy.svg"),
        BrandAsset("builtin_fundacyjny", "Katalog heraldyczny", "Logo", "Znak fundacyjny", "builtin:heraldry/herb-fundacyjny.svg"),
        BrandAsset("builtin_misjonarski", "Katalog heraldyczny", "Logo", "Znak misyjny", "builtin:heraldry/herb-misjonarski.svg"),
        BrandAsset("builtin_samorzadowy", "Katalog heraldyczny", "Godło", "Znak samorządowy", "builtin:heraldry/herb-samorzadowy.svg"),
        BrandAsset("builtin_zaslugi", "Katalog heraldyczny", "Herb", "Znak zasługi", "builtin:heraldry/herb-zaslugi.svg")
    )
    @Synchronized fun list(context: Context): List<BrandAsset> {
        val stored = runCatching {
            val f = File(dir(context), INDEX)
            if (!f.exists()) emptyList() else {
                val a = JSONArray(String(crypt(atomicRead(f), false), Charsets.UTF_8))
                (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
                    BrandAsset(o.getString("id"), o.getString("owner"), o.getString("kind"), o.getString("label"), o.getString("file"),
                        o.optString("rights"), o.optInt("version", 1), o.optLong("createdAt", 0L), o.optString("mimeType"))
                } }
            }
        }.getOrDefault(emptyList())
        val remoteNames = RemoteGraphicRepository.remoteResourceNames(context)
        return builtInAssets + generatedDrawableAssets.map { asset ->
            val name = asset.file.removePrefix("resource:")
            if (asset.file.startsWith("resource:") && name in remoteNames) asset.copy(file = "remote:$name") else asset
        } + stored
    }
    private fun save(context: Context, assets: List<BrandAsset>) {
        val a = JSONArray()
        assets.filterNot { it.file.startsWith("builtin:") || it.file.startsWith("resource:") || it.file.startsWith("remote:") }
            .forEach { x -> a.put(JSONObject().apply { put("id",x.id); put("owner",x.owner); put("kind",x.kind); put("label",x.label); put("file",x.file); put("rights",x.rights); put("version",x.version); put("createdAt",x.createdAt); put("mimeType",x.mimeType) }) }
        atomicWrite(File(dir(context), INDEX), crypt(a.toString().toByteArray(Charsets.UTF_8), true))
    }
    @Synchronized fun assignments(context: Context): List<BrandAssignment> = runCatching {
        val f = File(dir(context), ASSIGNMENTS_INDEX)
        if (!f.exists()) return emptyList()
        val a = JSONArray(String(crypt(atomicRead(f), false), Charsets.UTF_8))
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            BrandAssignment(o.getString("documentType"), o.getString("kind"), o.getString("assetId"))
        } }
    }.getOrDefault(emptyList())
    @Synchronized fun assign(context: Context, documentType: String, kind: String, assetId: String) {
        require(documentBrandTargets.any { it.first == documentType }) { "Nieznany rodzaj dokumentu." }
        val normalizedKind = normalizeAssetKind(kind)
        require(list(context).any { it.id == assetId && it.kind == normalizedKind }) { "Wybrany zasób nie istnieje lub ma inny rodzaj: $normalizedKind." }
        val next = assignments(context).filterNot { it.documentType == documentType && it.kind == normalizedKind } +
            BrandAssignment(documentType, normalizedKind, assetId)
        val a = JSONArray()
        next.forEach { x -> a.put(JSONObject().put("documentType", x.documentType).put("kind", x.kind).put("assetId", x.assetId)) }
        atomicWrite(File(dir(context), ASSIGNMENTS_INDEX), crypt(a.toString().toByteArray(Charsets.UTF_8), true))
    }
    @Synchronized fun unassign(context: Context, documentType: String, kind: String) {
        val a = JSONArray()
        assignments(context).filterNot { it.documentType == documentType && it.kind == kind }.forEach { x ->
            a.put(JSONObject().put("documentType", x.documentType).put("kind", x.kind).put("assetId", x.assetId))
        }
        atomicWrite(File(dir(context), ASSIGNMENTS_INDEX), crypt(a.toString().toByteArray(Charsets.UTF_8), true))
    }
    private fun imageById(context: Context, assetId: String, knownAsset: BrandAsset? = null): android.graphics.Bitmap? = runCatching {
        val asset = knownAsset?.takeIf { it.id == assetId } ?: list(context).firstOrNull { it.id == assetId } ?: return null
        if (asset.file.startsWith("remote:")) {
            val name = asset.file.removePrefix("remote:")
            return RemoteGraphicRepository.cachedGraphicBitmap(context, name)
                ?: RemoteGraphicRepository.thumbnailBitmap(context, name)
        }
        if (asset.file.startsWith("resource:")) {
            val name = asset.file.removePrefix("resource:")
            val resourceId = context.resources.getIdentifier(name, "drawable", context.packageName)
            if (resourceId == 0) return null
            val drawable = context.getDrawable(resourceId) ?: return null
            val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(1024) ?: 512
            val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(1024) ?: 512
            return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, width, height)
                drawable.draw(canvas)
            }
        }
        val storedBytes = if (asset.file.startsWith("builtin:")) {
            context.assets.open(asset.file.removePrefix("builtin:")).use { it.readBytes() }
        } else {
            crypt(atomicRead(File(dir(context), asset.file)), false)
        }
        val bytes = if (asset.file.endsWith(".b64")) android.util.Base64.decode(String(storedBytes, Charsets.US_ASCII), android.util.Base64.DEFAULT) else storedBytes
        decodeImage(bytes)
    }.getOrNull()
    private fun assignmentKeys(documentType: String, owner: String): List<String> {
        val lower = owner.lowercase(java.util.Locale.ROOT)
        val role = when {
            documentType.startsWith("church_bishop") || documentType == "church_orders" -> "church_bishop"
            documentType.startsWith("church_archbishop") -> "church_archbishop"
            documentType.startsWith("church_cardinal") -> "church_cardinal"
            documentType.startsWith("church_abbot") -> "church_abbot"
            documentType.startsWith("church_minister") || documentType == "church_jurisdiction" -> "church_minister"
            documentType.startsWith("missionary_") -> "church_missionary"
            documentType == "training" || documentType == "student" -> "professional_education"
            documentType == "professional" && listOf("lekar", "medycz", "fizjoter", "pielęg", "diagnost").any { lower.contains(it) } -> "professional_medical"
            documentType == "professional" && listOf("nauczyc", "pedagog", "wykładow", "szkol").any { lower.contains(it) } -> "professional_education"
            documentType == "professional" && listOf("terapeut", "masaż", "masaz", "naturop", "zielarz").any { lower.contains(it) } -> "professional_therapeutic"
            documentType == "professional" -> "professional_other"
            documentType in setOf("entity", "business", "registry") && listOf("fundac").any { lower.contains(it) } -> "organization_foundation"
            documentType in setOf("entity", "business", "registry") && listOf("koś", "kosci", "parafi", "wspólnot").any { lower.contains(it) } -> "organization_church"
            documentType in setOf("entity", "business", "registry") && listOf("spół", "spol", "firma", "przedsięb").any { lower.contains(it) } -> "organization_company"
            documentType in setOf("entity", "business", "registry") && listOf("stowarz", "organizac").any { lower.contains(it) } -> "organization_association"
            documentType == "family" -> "organization_family"
            else -> ""
        }
        val fallback = when {
            (documentType == "church" || documentType.startsWith("church_") || documentType.startsWith("ecumenical_") || documentType.startsWith("missionary_")) || documentType.startsWith("ecumenical_") || documentType.startsWith("missionary_") -> "church"
            documentType.startsWith("organization_") -> "entity"
            else -> ""
        }
        val candidates = if (documentType == "professional" || documentType in setOf("entity", "business", "registry"))
            listOf(role, documentType, fallback)
        else listOf(documentType, role, fallback)
        return candidates.filter { it.isNotBlank() }.distinct()
    }
    fun imageForDocument(context: Context, documentType: String, owner: String, kind: String): android.graphics.Bitmap? {
        val all = assignments(context)
        val assigned = assignmentKeys(documentType, owner).firstNotNullOfOrNull { key ->
            all.lastOrNull { it.documentType == key && it.kind == kind }
        }
        return assigned?.let { imageById(context, it.assetId) }
            ?: if (kind == "Tło dokumentu" && documentType.startsWith("church_")) {
                imageById(context, "builtin_drawable_file_00000000d588820a9b141a8f2f8df7c5")
                    ?: image(context, owner, kind)
            } else if (documentType == "identity" && kind == "Tło dokumentu") {
                imageById(context, "builtin_drawable_file_00000000f5b0820a9499b70ab02da04b")
                    ?: image(context, owner, kind)
            } else image(context, owner, kind)
    }
    private fun authorizationFor(asset: BrandAsset): InstitutionalAssetAuthorization? = runCatching {
        val metadata = JSONObject(asset.rights)
        InstitutionalAssetAuthorization(
            owner = metadata.optString("owner", asset.owner),
            sourceUrl = metadata.getString("sourceUrl"),
            rightsBasis = metadata.getString("rightsBasis"),
            authorizationReference = metadata.getString("authorizationReference"),
            verifiedBy = metadata.getString("verifiedBy"),
            version = metadata.optString("version", asset.version.toString()),
            effectiveFrom = java.time.LocalDate.parse(metadata.getString("effectiveFrom")),
            effectiveUntil = metadata.optString("effectiveUntil").takeIf { it.isNotBlank() }?.let(java.time.LocalDate::parse),
            permittedKinds = metadata.optJSONArray("permittedKinds")?.let { kinds ->
                buildSet { for (index in 0 until kinds.length()) add(kinds.optString(index)) }
            } ?: emptySet()
        )
    }.getOrNull()

    /**
     * Institution-supplied graphics are rendered only for asset types explicitly
     * covered by a current provenance/permission record. Handwritten signatures
     * and security holograms are never synthesized or reproduced as artwork.
     */
    fun authorizedImageForDocument(context: Context, documentType: String, owner: String, kind: String): android.graphics.Bitmap? {
        if (kind in setOf("Wzór podpisu odręcznego", "Grafika hologramu / zabezpieczenia")) return null
        val assigned = assignmentKeys(documentType, owner).asSequence()
            .flatMap { key -> assignments(context).asSequence().filter { it.documentType == key && it.kind == kind } }
            .lastOrNull()
        val asset = assigned?.assetId?.let { id -> list(context).firstOrNull { it.id == id } }
            ?: list(context).lastOrNull { it.owner.equals(owner, ignoreCase = true) && it.kind == kind }
            ?: return null
        if (!InstitutionalAssetPolicy.mayRender(kind, authorizationFor(asset))) return null
        return imageById(context, asset.id)
    }
    suspend fun ensureFullGraphicsForPdf(context: Context, documentType: String, owner: String) {
        val assets = list(context)
        val assignedIds = assignments(context)
            .filter { it.documentType in assignmentKeys(documentType, owner).toSet() }
            .map { it.assetId }
            .toSet()
        val assignedRemoteNames = assets.filter { it.id in assignedIds }
            .mapNotNull { it.file.takeIf { file -> file.startsWith("remote:") }?.removePrefix("remote:") }
        val ownerFallbackNames = assets.filter {
            it.owner.equals(owner, ignoreCase = true) &&
                it.kind in setOf("Flaga", "Logo", "Herb", "Godło", "Tło dokumentu", "Znak wodny", "Pieczęć") &&
                it.file.startsWith("remote:")
        }.map { it.file.removePrefix("remote:") }
        (assignedRemoteNames + ownerFallbackNames).distinct()
            .forEach { name -> RemoteGraphicRepository.fullGraphicFile(context, name) }
    }
    fun preview(context: Context, assetId: String, knownAsset: BrandAsset? = null): android.graphics.Bitmap? =
        imageById(context, assetId, knownAsset)
    fun fileBytes(context: Context, assetId: String, knownAsset: BrandAsset? = null): ByteArray? = runCatching {
        val asset = knownAsset?.takeIf { it.id == assetId } ?: list(context).firstOrNull { it.id == assetId } ?: return null
        if (asset.file.startsWith("remote:")) {
            val name = asset.file.removePrefix("remote:")
            val cached = RemoteGraphicRepository.cachedGraphicFile(context, name) ?: return null
            return cached.readBytes()
        } else if (asset.file.startsWith("resource:")) {
            val name = asset.file.removePrefix("resource:")
            val id = context.resources.getIdentifier(name, "drawable", context.packageName)
            if (id == 0) return null
            return context.resources.openRawResource(id).use { it.readBytes() }
        } else if (asset.file.startsWith("builtin:")) {
            val stored = context.assets.open(asset.file.removePrefix("builtin:")).use { it.readBytes() }
            if (asset.file.endsWith(".b64")) android.util.Base64.decode(String(stored, Charsets.US_ASCII), android.util.Base64.DEFAULT) else stored
        } else crypt(atomicRead(File(dir(context), asset.file)), false)
    }.getOrNull()

    /** Exports custom library files and their document assignments. Bundled resources remain app resources. */
    @Synchronized
    fun exportArchive(context: Context): String {
        val root = JSONObject().put("version", 1)
        val assets = JSONArray()
        list(context).filter { !it.file.startsWith("builtin:") && !it.file.startsWith("resource:") && !it.file.startsWith("remote:") }.forEach { asset ->
            val file = File(dir(context), asset.file)
            require(file.isFile) { "Brak pliku zasobu: ${asset.label}" }
            val bytes = crypt(atomicRead(file), false)
            assets.put(JSONObject()
                .put("id", asset.id).put("owner", asset.owner).put("kind", asset.kind)
                .put("label", asset.label)
                .put("bytes", java.util.Base64.getEncoder().encodeToString(bytes))
                .put("rights", asset.rights).put("version", asset.version).put("createdAt", asset.createdAt)
                .put("mimeType", asset.mimeType))
        }
        val assigned = JSONArray()
        assignments(context).forEach { item ->
            assigned.put(JSONObject().put("documentType", item.documentType)
                .put("kind", item.kind).put("assetId", item.assetId))
        }
        root.put("assets", assets).put("assignments", assigned)
        return root.toString()
    }

    @Synchronized
    fun importArchive(context: Context, raw: String) {
        // Ograniczamy rozmiar całego dokumentu przed utworzeniem drzewa JSONObject.
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_ARCHIVE_BYTES) {
            "Archiwum biblioteki przekracza limit 64 MB."
        }
        val root = JSONObject(raw)
        require(root.optInt("version") == 1) { "Nieobsługiwana wersja biblioteki zasobów." }
        val existingAssets = list(context)
        val reservedIds = existingAssets.filter {
            it.file.startsWith("builtin:") || it.file.startsWith("resource:")
        }.mapTo(HashSet()) { it.id }

        data class PreparedAsset(val asset: BrandAsset, val bytes: ByteArray)
        val assets = root.optJSONArray("assets") ?: JSONArray()
        require(assets.length() <= MAX_ARCHIVE_ASSETS) { "Archiwum zawiera zbyt wiele zasobów." }
        val prepared = ArrayList<PreparedAsset>(assets.length())
        val seenIds = HashSet<String>()
        var totalBytes = 0L

        // Najpierw walidujemy CAŁE archiwum. Żaden plik ani indeks nie jest
        // modyfikowany, dopóki wszystkie zasoby i przypisania nie przejdą kontroli.
        for (index in 0 until assets.length()) {
            val item = assets.getJSONObject(index)
            val id = item.getString("id")
            require(
                id.matches(Regex("[A-Za-z0-9_-]{1,80}")) &&
                    id !in reservedIds && seenIds.add(id)
            ) {
                "Nieprawidłowy, zarezerwowany lub powtórzony identyfikator zasobu."
            }
            val kind = normalizeAssetKind(item.getString("kind"))
            val encoded = item.getString("bytes")
            // Base64 zwiększa rozmiar o około 1/3; odrzucamy zbyt duży tekst
            // zanim zostanie zdekodowany do kolejnej kopii danych.
            require(encoded.length <= ((MAX_IMAGE + 2) / 3) * 4) {
                "Zasób przekracza limit 12 MB."
            }
            val bytes = java.util.Base64.getDecoder().decode(encoded)
            require(bytes.isNotEmpty() && bytes.size <= MAX_IMAGE) {
                "Zasób przekracza limit 12 MB."
            }
            totalBytes += bytes.size
            require(totalBytes <= MAX_ARCHIVE_ASSET_BYTES) {
                "Łączny rozmiar zasobów archiwum przekracza limit 48 MB."
            }
            val mimeType = item.optString("mimeType").take(120)
            val isSvg = SvgSafetyValidator.looksLikeSvg(bytes)
            val isXml = mimeType == "application/xml" || mimeType == "text/xml"
            if (isSvg) SvgSafetyValidator.validate(bytes)
            if (isXml) validateInstitutionalSymbolXml(bytes)
            if (kind in imageKinds && mimeType != "application/pdf" && !isXml) {
                decodeImage(bytes).recycle()
            }
            val extension = when {
                isSvg -> ".svg.enc"
                isXml -> ".xml.enc"
                kind == "Certyfikat" -> ".cer.enc"
                kind == "Załącznik tekstowy" -> ".txt.enc"
                kind == "Załącznik" -> ".bin.enc"
                else -> ".asset.enc"
            }
            val asset = BrandAsset(
                id, item.optString("owner").take(120), kind,
                item.optString("label").take(180), "$id$extension",
                item.optString("rights").take(2048), item.optInt("version", 1).coerceAtLeast(1),
                item.optLong("createdAt", System.currentTimeMillis()), mimeType
            )
            prepared += PreparedAsset(asset, bytes)
        }

        val restored = existingAssets.associateBy { it.id }.toMutableMap()
        prepared.forEach { restored[it.asset.id] = it.asset }

        val validIds = restored.keys
        val assigned = root.optJSONArray("assignments") ?: JSONArray()
        require(assigned.length() <= MAX_ARCHIVE_ASSIGNMENTS) {
            "Archiwum zawiera zbyt wiele przypisań zasobów."
        }
        val next = assignments(context).associateBy { it.documentType to it.kind }.toMutableMap()
        for (index in 0 until assigned.length()) {
            val item = assigned.getJSONObject(index)
            val documentType = item.getString("documentType")
            val kind = normalizeAssetKind(item.getString("kind"))
            val assetId = item.getString("assetId")
            require(documentBrandTargets.any { it.first == documentType } && assetId in validIds) {
                "Nieprawidłowe przypisanie zasobu do dokumentu."
            }
            require(restored[assetId]?.kind == kind) {
                "Rodzaj przypisanego zasobu nie jest zgodny z kategorią."
            }
            next[documentType to kind] = BrandAssignment(documentType, kind, assetId)
        }

        // Po zakończeniu pełnej walidacji zapisujemy zasoby i indeksy.
        prepared.forEach { item ->
            atomicWrite(File(dir(context), item.asset.file), crypt(item.bytes, true))
        }
        save(context, restored.values.toList())
        val array = JSONArray()
        next.values.forEach { item ->
            array.put(JSONObject().put("documentType", item.documentType)
                .put("kind", item.kind).put("assetId", item.assetId))
        }
        atomicWrite(File(dir(context), ASSIGNMENTS_INDEX), crypt(array.toString().toByteArray(Charsets.UTF_8), true))
    }

    private fun decodeAndroidDrawableXml(context: Context, bytes: ByteArray): Bitmap {
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        val drawable = Drawable.createFromXml(context.resources, parser, context.theme)
        val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(1024) ?: 512
        val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(1024) ?: 512
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)
        }
    }

    private fun decodeImage(bytes: ByteArray): android.graphics.Bitmap {
        if (!SvgSafetyValidator.looksLikeSvg(bytes)) {
            // Limit dimensions before allocating pixel storage. A small compressed
            // image can otherwise expand into an unexpectedly large bitmap.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            require(bounds.outWidth in 1..4096 && bounds.outHeight in 1..4096 &&
                bounds.outWidth.toLong() * bounds.outHeight <= 16_000_000L) {
                "Obraz ma zbyt duże wymiary. Maksymalnie 4096 × 4096 pikseli i 16 megapikseli."
            }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalArgumentException("Nieobsługiwany lub uszkodzony obraz. Wybierz PNG, JPEG, WebP lub poprawny SVG.")
        }
        SvgSafetyValidator.validate(bytes)
        val raw = Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        val svg = com.caverock.androidsvg.SVG.getFromString(SvgSafetyValidator.sanitizeMarkup(raw))
        val picture = svg.renderToPicture()
        val bitmap = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888)
        val sourceWidth = picture.width.coerceAtLeast(1).toFloat()
        val sourceHeight = picture.height.coerceAtLeast(1).toFloat()
        val scale = minOf(512f / sourceWidth, 512f / sourceHeight)
        val canvas = Canvas(bitmap)
        canvas.translate((512f - sourceWidth * scale) / 2f, (512f - sourceHeight * scale) / 2f)
        canvas.scale(scale, scale)
        canvas.drawPicture(picture)
        return bitmap
    }

    @Synchronized
    fun importBytes(
        context: Context, owner: String, kind: String, label: String, bytes: ByteArray,
        rights: String = "", version: Int = 1, createdAt: Long = System.currentTimeMillis(), mimeType: String = "",
        assetId: String = UUID.randomUUID().toString()
    ): BrandAsset {
        val normalizedKind = normalizeAssetKind(kind)
        require(assetId.matches(Regex("[A-Za-z0-9_-]{1,80}"))) { "Nieprawidłowy identyfikator zasobu." }
        require(bytes.isNotEmpty() && bytes.size <= MAX_IMAGE) { "Plik zasobu przekracza limit 12 MB." }
        val isSvg = SvgSafetyValidator.looksLikeSvg(bytes)
        val isXml = mimeType == "application/xml" || mimeType == "text/xml"
        if (isSvg) SvgSafetyValidator.validate(bytes)
        if (isXml) validateInstitutionalSymbolXml(bytes)
        if (normalizedKind in imageKinds && mimeType != "application/pdf" && !isXml) decodeImage(bytes).recycle()
        val extension = when {
            isSvg -> ".svg.enc"
            isXml -> ".xml.enc"
            normalizedKind == "Certyfikat" -> ".cer.enc"
            normalizedKind == "Załącznik tekstowy" -> ".txt.enc"
            normalizedKind == "Załącznik" -> ".bin.enc"
            else -> ".asset.enc"
        }
        val file = assetId + extension
        atomicWrite(File(dir(context), file), crypt(bytes, true))
        val asset = BrandAsset(assetId, owner.trim(), normalizedKind, label.trim().ifBlank { normalizedKind }, file,
            rights.take(2048), version.coerceAtLeast(1), createdAt, mimeType.take(120))
        save(context, list(context).filterNot { it.file.startsWith("builtin:") || it.file.startsWith("resource:") }
            .filterNot { it.id == assetId } + asset)
        return asset
    }

    @Synchronized fun import(context: Context, uri: Uri, owner: String, kind: String, label: String, rights: String = "") {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192); var total = 0
            while (true) { val n=input.read(buffer); if(n<0) break; total+=n; require(total<=MAX_IMAGE) { "Plik przekracza limit 12 MB." }; out.write(buffer,0,n) }
            out.toByteArray()
        } ?: error("Nie można odczytać pliku.")
        require(bytes.isNotEmpty()) { "Wybrany zasób jest pusty." }
        val mime = context.contentResolver.getType(uri).orEmpty()
        importBytes(context, owner, kind, label, bytes, rights = rights, mimeType = mime)
    }
    fun image(context: Context, owner: String, kind: String) : android.graphics.Bitmap? = runCatching {
        val asset=list(context).lastOrNull { it.owner.equals(owner,true) && it.kind==kind } ?: return null
        if (asset.file.startsWith("remote:")) {
            val name = asset.file.removePrefix("remote:")
            return RemoteGraphicRepository.cachedGraphicBitmap(context, name)
                ?: RemoteGraphicRepository.thumbnailBitmap(context, name)
        }
        if (asset.file.startsWith("resource:")) {
            val resourceId = context.resources.getIdentifier(asset.file.removePrefix("resource:"), "drawable", context.packageName)
            if (resourceId == 0) return null
            val drawable = context.getDrawable(resourceId) ?: return null
            val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(1024) ?: 512
            val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(1024) ?: 512
            return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, width, height)
                drawable.draw(canvas)
            }
        }
        val bytes = if (asset.file.startsWith("builtin:")) {
            context.assets.open(asset.file.removePrefix("builtin:")).use { it.readBytes() }
        } else crypt(atomicRead(File(dir(context),asset.file)),false)
        if (asset.mimeType == "application/xml" || asset.mimeType == "text/xml") {
            if (SvgSafetyValidator.looksLikeSvg(bytes)) decodeImage(bytes)
            else decodeAndroidDrawableXml(context, bytes)
        } else decodeImage(bytes)
    }.getOrNull()
    @Synchronized fun delete(context: Context, id: String) {
        val old=list(context)
        val selected=old.firstOrNull { it.id==id } ?: return
        if (selected.file.startsWith("builtin:") || selected.file.startsWith("remote:")) return
        File(dir(context),selected.file).delete()
        save(context,old.filterNot { it.id==id || it.file.startsWith("builtin:") })
        val retained = assignments(context).filterNot { it.assetId == id }
        val index = JSONArray()
        retained.forEach { item -> index.put(JSONObject().put("documentType",item.documentType).put("kind",item.kind).put("assetId",item.assetId)) }
        atomicWrite(File(dir(context),ASSIGNMENTS_INDEX),crypt(index.toString().toByteArray(Charsets.UTF_8),true))
    }
}

@Composable
internal fun AssignedDocumentBrandPreview(documentType: String, owner: String, title: String, subtitle: String = "") {
    val context = LocalContext.current
    val brand = remember(documentType, owner) {
        Pair(
            DocumentBrandStore.imageForDocument(context, documentType, owner, "Logo"),
            DocumentBrandStore.imageForDocument(context, documentType, owner, "Herb")
                ?: DocumentBrandStore.imageForDocument(context, documentType, owner, "Godło")
        )
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (brand.first != null) Image(brand.first!!.asImageBitmap(), contentDescription = "Logo przypisane do dokumentu", modifier = Modifier.size(42.dp), contentScale = ContentScale.Fit)
            if (brand.second != null) Image(brand.second!!.asImageBitmap(), contentDescription = "Herb lub godło przypisane do dokumentu", modifier = Modifier.size(42.dp), contentScale = ContentScale.Fit)
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (brand.first == null && brand.second == null) Text("Brak przypisanego logo, herbu lub godła", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun documentTypeForTitle(title: String): String {
    val value = title.lowercase(Locale.ROOT)
    return when {
        value.contains("akt urodzenia") -> "birth_extract"
        value.contains("akt małżeństwa") || value.contains("akt malzenstwa") -> "marriage_extract"
        value.contains("akt zgonu") || value.contains("odpis aktu zgonu") -> "death_extract"
        value.contains("karta dużej rodziny") || value.contains("karta duzej rodziny") -> "large_family"
        value.contains("honorowego dawcy krwi") || value.contains("dawcy krwi") -> "blood_donor"
        value.contains("legitymacja osoby z niepełnosprawnością") || value.contains("legitymacja osoby z niepelnosprawnoscia") -> "disability_card"
        value.contains("dowód rejestracyjny") || value.contains("dowod rejestracyjny") -> "vehicle_registration"
        value.contains("oc pojazdu") -> "insurance_vehicle"
        value.contains("oc zawod") -> "insurance_professional"
        value.contains("oc w życiu prywatnym") || value.contains("oc w zyciu prywatnym") -> "insurance_private"
        value.contains("oc działalności") || value.contains("oc dzialalnosci") -> "insurance_business"
        value.contains("niekaralności") || value.contains("niekaralnosci") -> "criminal_record"
        value.contains("podróży służbowej") || value.contains("podrozy sluzbowej") || value.contains("misji międzynarodowej") -> "mission_travel"
        value.contains("europejska karta ubezpieczenia zdrowotnego") || value.contains("ekuz") -> "ehic"
        value.contains("zgodności kwalifikacji") || value.contains("zgodnosci kwalifikacji") || value.contains("zgodności wykształcenia") || value.contains("zgodnosci wyksztalcenia") -> "eu_education"
        value.contains("odpis") && value.contains("rejestr") -> "registry"
        value.contains("spół") || value.contains("spol") || value.contains("firm") || value.contains("przedsięb") || value.contains("przedsieb") -> "business"
        value.contains("fundac") -> "organization_foundation"
        value.contains("stowarz") -> "organization_association"
        value.contains("instytucja szkoleniowa") || value.contains("kwalifikac") || value.contains("zawodow") -> "professional_education"
        value.contains("jednostka lokalna") || value.contains("rejestr") -> "registry"
        value.contains("pdf") || value.contains("podpis elektroniczn") -> "signed_pdf"
        value.contains("importowan") || value.contains("własne — pliki") -> "imported"
        value.contains("karta lojal") || value.contains("lojalności") -> "loyalty_cards"
        value.contains("paszport") -> "passport"
        value.contains("rodow") || value.contains("rodu") || value.contains("rodzinn") -> "family"
        value.contains("poselsk") || value.contains("parlament") -> "parliament"
        value.contains("kursant") || value.contains("uczestnika kurs") || value.contains("kursu") -> "training"
        value.contains("student") || value.contains("uczn") || value.contains("szkoln") -> "student"
        value.contains("arcybiskup") -> "church_archbishop"
        value.contains("kardynał") || value.contains("kardynal") -> "church_cardinal"
        value.contains("biskup") -> "church_bishop"
        value.contains("opat") -> "church_abbot"
        value.contains("misjon") || value.contains("pdm") || value.contains("pum") -> "church_missionary"
        value.contains("posług") || value.contains("urząd kościel") || value.contains("urzad kosciel") -> "church_minister"
        value.contains("kościel") || value.contains("kosciel") -> "church"
        value.contains("orzeczen") || value.contains("niepełnospraw") || value.contains("niepelnospraw") ||
            value.contains("zaświadczen") || value.contains("zaswiadczen") -> "disability"
        value.contains("lojalności") || value.contains("lojalnosci") -> "loyalty"
        value.contains("rachunk") || value.contains("bankow") -> "bank_accounts"
        value.contains("szczepien") || value.contains("szczepień") -> "vaccines"
        value.contains("dzieci") || value.contains("dziecka") -> "children"
        value.contains("cywil") || value.contains("urodzen") || value.contains("małżeń") ||
            value.contains("malzen") || value.contains("zgon") || value.contains("meldun") -> "civil"
        value.contains("medycz") || value.contains("fizjoter") || value.contains("pielęg") || value.contains("diagnost") -> "professional_medical"
        value.contains("nauczyc") || value.contains("pedagog") || value.contains("edukac") || value.contains("szkol") -> "professional_education"
        value.contains("terapeut") || value.contains("masaż") || value.contains("masaz") || value.contains("naturop") -> "professional_therapeutic"
        value.contains("zawod") || value.contains("kwalifikac") -> "professional"
        value.contains("fundac") -> "organization_foundation"
        value.contains("stowarz") -> "organization_association"
        value.contains("kośció") || value.contains("koscio") || value.contains("parafi") || value.contains("wspólnot") -> "organization_church"
        value.contains("spół") || value.contains("spol") || value.contains("przedsięb") || value.contains("przedsieb") -> "organization_company"
        value.contains("podmiot") || value.contains("organizac") -> "entity"
        value.contains("tożsamo") || value.contains("tozsamos") || value.contains("dowód") || value.contains("dowod") -> "identity"
        else -> "official"
    }
}

private fun isFamilyDocument(title: String): Boolean {
    val t = title.lowercase(Locale.ROOT)
    return t.contains("rodow") || t.contains("rodu") || t.contains("rodzinn")
}

private fun isChurchDocument(title: String): Boolean {
    val t = title.lowercase(Locale.ROOT)
    return listOf("kościel", "kosciel", "papiesk", "papież", "papiez", "misjon", "sakrament", "kanonicz", "biskup", "parafi", "szafarz", "liturg", "święce", "swiece", "konsekr", "jurysdykc", "diecez", "ekumen").any { t.contains(it) }
}

internal fun defaultDocumentFlag(context: Context, title: String): Bitmap? {
    val normalized = title.lowercase(Locale.ROOT)
    val assetId = when {
        listOf("watykan", "papies", "stolica apostolska", "kościel", "kosciel", "biskup", "kardynał", "kardynal").any { normalized.contains(it) } ->
            "builtin_drawable_flag_vatican_vector"
        else -> "builtin_drawable_flag_poland_vector"
    }
    return DocumentBrandStore.preview(context, assetId)
        ?: BitmapFactory.decodeResource(context.resources, R.drawable.institutions_polish_flag)
}

internal fun defaultDocumentEmblem(context: Context, title: String): Bitmap? {
    val normalized = title.lowercase(Locale.ROOT)
    val assetId = when {
        isFamilyDocument(title) -> "builtin_rodu_dab"
        isChurchDocument(title) && listOf("biskup", "arcybiskup", "kardynał", "kardynal").any { normalized.contains(it) } -> "builtin_biskupi_pelny"
        isChurchDocument(title) -> "builtin_misjonarski"
        normalized.contains("medycz") || normalized.contains("pacjent") || normalized.contains("zdrow") -> "builtin_medyczny"
        normalized.contains("nauk") || normalized.contains("doktor") -> "builtin_naukowy"
        normalized.contains("fundac") || normalized.contains("organizac") -> "builtin_fundacyjny"
        else -> ""
    }
    val selected = assetId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) }
    return selected
        ?: DocumentBrandStore.preview(context, "builtin_polish_emblem")
        ?: BitmapFactory.decodeResource(context.resources, R.drawable.a_clean_vector_style_emblem_on_a_transparent_backg)
}

internal fun defaultDocumentBackgroundResourceId(title: String): Int {
    val normalized = title.lowercase(Locale.ROOT)
    return when {
        // Dokumenty rodowe i rodzinne.
        isFamilyDocument(title) && (normalized.contains("paszport") || normalized.contains("podróż") || normalized.contains("podroz")) ->
            R.drawable.doc_02_paszport_rodowy_jasny
        isFamilyDocument(title) && (normalized.contains("orzeczenie") || normalized.contains("niepełnospraw") || normalized.contains("niepelnospraw")) ->
            R.drawable.doc_03_orzeczenie_rodowe_jasne
        isFamilyDocument(title) -> R.drawable.doc_01_karta_rodowa_jasna

        // Dokumenty tożsamości i podróży.
        normalized.contains("paszport") || normalized.contains("passport") -> R.drawable.doc_02_paszport_rodowy_jasny
        normalized.contains("dowód") || normalized.contains("dowod") ||
            normalized.contains("tożsamo") || normalized.contains("tozsamos") ||
            normalized.contains("profil") || normalized.contains("obywatel") ->
            R.drawable.identity_document_background_full

        // Domyślne poziome tło legitymacji pozostaje w pełnej rozdzielczości w APK.
        normalized.contains("legitymacj") -> R.drawable.tlo_poziome_oryginal

        // Dokumenty służby zbrojnej — legitymacje i certyfikaty otrzymują
        // tła odpowiadające rodzajowi dokumentu zamiast ogólnego baneru.
        normalized.contains("wojskow") || normalized.contains("sztuk walki") ||
            normalized.contains("strzeleck") || normalized.contains("łucznicz") ||
            normalized.contains("lucznicz") || normalized.contains("ochroniarsk") ->
            R.drawable.doc_02_legitymacja_zawodowa
        normalized.contains("rekonstrukc") || normalized.contains("historyczn") ->
            R.drawable.doc_06_przynaleznosc_rodowa_organizacyjna
        normalized.contains("taktycz") || normalized.contains("surwiwal") ||
            normalized.contains("szkolenia obronnego") || normalized.contains("certyfikat") ->
            R.drawable.doc_03_certyfikat_ukonczenia_kursu

        // Legitymacje i dokumenty zawodowe.
        normalized.contains("poselsk") || normalized.contains("senatorsk") || normalized.contains("parlament") ->
            R.drawable.documents_deputy_legitimacy
        normalized.contains("uczn") || normalized.contains("student") || normalized.contains("szkoln") ||
            normalized.contains("doktorant") ->
            R.drawable.documents_course_legitimacy
        normalized.contains("kursant") || normalized.contains("kursu") || normalized.contains("szkoleni") ||
            normalized.contains("ukończenia kurs") || normalized.contains("ukonczenia kurs") ->
            R.drawable.documents_student_legitimacy
        normalized.contains("zawodow") || normalized.contains("pracown") ||
            normalized.contains("wykonywania zawodu") || normalized.contains("kwalifikac") ->
            R.drawable.doc_02_legitymacja_zawodowa

        // Zdrowie, niepełnosprawność i dokumentacja medyczna.
        normalized.contains("niepełnospraw") || normalized.contains("niepelnospraw") ||
            normalized.contains("orzeczenie") || normalized.contains("orzeczenia") ||
            normalized.contains("disability") ->
            R.drawable.doc_02_orzeczenie_niepelnosprawnosc_niebieskie
        normalized.contains("szczep") || normalized.contains("vaccin") ->
            R.drawable.doc_04_ksiazeczka_szczepien
        normalized.contains("pacjent") || normalized.contains("medycz") || normalized.contains("zdrow") ->
            R.drawable.art_05_karta_pacjenta

        // Dokumenty kościelne i misyjne.
        normalized.contains("misjon") || normalized.contains("papiesk") || normalized.contains("pdm") ||
            normalized.contains("pum") -> R.drawable.doc_03_misjonarstwo_pdm_pum
        isChurchDocument(title) || normalized.contains("kościo") || normalized.contains("kosció") ->
            R.drawable.church_communities

        // Dokumenty cywilne, rejestrowe, organizacyjne i zaświadczenia.
        normalized.contains("fundac") || normalized.contains("stowarz") || normalized.contains("firm") ||
            normalized.contains("spół") || normalized.contains("spol") || normalized.contains("organizac") ||
            normalized.contains("rejestr podmiot") || normalized.contains("odpis rejestru") ->
            R.drawable.doc_06_przynaleznosc_rodowa_organizacyjna
        normalized.contains("cywil") || normalized.contains("urodzen") || normalized.contains("małżeń") ||
            normalized.contains("malzen") || normalized.contains("zgon") || normalized.contains("meldun") ||
            normalized.contains("urzęd") || normalized.contains("urzed") || normalized.startsWith("akt ") ||
            normalized.startsWith("odpis ") || normalized.contains("rejestr") ->
            R.drawable.civil_document_background_full
        normalized.contains("certyfikat") || normalized.contains("ukończenia") || normalized.contains("ukonczenia") ->
            R.drawable.doc_03_certyfikat_ukonczenia_kursu
        normalized.contains("zaświadczen") || normalized.contains("zaswiadczen") ->
            R.drawable.doc_04_zaswiadczenie
        normalized.contains("lojalno") || normalized.contains("karta") ->
            R.drawable.documents_document_wallet_banner
        else -> R.drawable.documents_document_wallet_banner
    }
}

internal fun defaultDocumentBackground(context: Context, title: String): Bitmap? =
    BitmapFactory.decodeResource(context.resources, defaultDocumentBackgroundResourceId(title))

private fun decodeCredentialPhoto(encoded: String?): Bitmap? = runCatching {
    val source = encoded?.trim().orEmpty()
    if (source.isBlank()) return null
    val payload = source.substringAfter("base64,", source)
        .filterNot(Char::isWhitespace)
    val bytes = android.util.Base64.decode(payload, android.util.Base64.DEFAULT)
    require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 900 || bounds.outHeight / sample > 900) sample *= 2
    BitmapFactory.decodeByteArray(
        bytes, 0, bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample }
    )
}.getOrNull()

private fun createDocumentQr(payload: String): Bitmap? = runCatching {
    val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.MARGIN to 1
    )
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 360, 360, hints)
    Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).also { bitmap ->
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
}.getOrNull()

@Composable
internal fun DocumentIdentityTemplate(
    title: String,
    values: Map<String, String>,
    owner: String = "",
    photoOverride: Bitmap? = null,
    validity: String = values.entries.firstOrNull { it.key.contains("status", true) }?.value.orEmpty(),
    documentType: String = documentTypeForTitle(title),
    showReverse: Boolean = false,
    assetRevision: Int = 0
) {
    val context = LocalContext.current
    val settings = rememberLegitimacyPreviewSettings(documentType).value
    val photo = remember(owner, photoOverride, assetRevision, values["photo"]) {
        photoOverride ?: decodeCredentialPhoto(values["photo"])
            ?: DocumentBrandStore.image(context, owner, "Fotografia")
    }
    val fieldOptions = credentialFieldOptions(documentType)
    fun stableFieldKey(label: String): String {
        val value = label.lowercase(Locale.ROOT)
        return when {
            value.contains("miejsce w rodzie") -> "familyRole"
            value.contains("nazwa rodu") -> "familyName"
            value.contains("linia") || value.contains("gałąź") -> "familyLine"
            value.contains("nazwa programu") -> "loyaltyName"
            value.contains("nazwa rachunku") -> "accountName"
            value.contains("relacja") -> "childRelationship"
            value.contains("opiekun") -> "guardianName"
            value.contains("data szczepienia") -> "vaccineDate"
            value.contains("dawka") -> "vaccineDose"
            value.contains("seria") -> "vaccineBatch"
            value.contains("podmiot wykonujący") -> "vaccineIssuer"
            value.contains("specjalność") -> "professionalSpeciality"
            value.contains("zakres kwalifikacji") -> "professionalQualification"
            value.contains("stanowisko") -> "contactTitle"
            value.contains("strona internetowa") -> "contactUrl"
            value.contains("nazwa organizacji") && documentType == "profile" -> "contactOrganization"
            value.contains("rodzaj aktu") -> "civilActType"
            value.contains("rodzaj odpisu") -> "civilExtractType"
            value.contains("data i miejsce zawarcia małżeństwa") || value.contains("data zawarcia małżeństwa") -> "marriageDate"
            value.contains("data i miejsce zgonu") || value.contains("data zgonu") -> "deathDate"
            value.contains("osoba zmarła") || value.contains("osoba zmarla") -> "deceasedName"
            value.contains("małżonkowie") || value.contains("malzonkowie") -> "spouseNames"
            value.contains("liczba oddanych litrów") || value.contains("liczba oddanych litrow") -> "bloodDonorLitres"
            value.contains("stopień") -> if (documentType == "blood_donor") "bloodDonorTitle" else "disabilityDegree"
            value.contains("data przyznania") -> "bloodDonorIssueDate"
            value.contains("numer rejestracyjny") -> "vehicleRegistrationNumber"
            value == "vin" || value.contains(" vin") -> "vehicleVin"
            value.contains("marka i model") -> "vehicleMakeModel"
            value.contains("numer dowodu") -> "vehicleDocumentNumber"
            value.contains("posiadacz") && documentType in setOf("loyalty", "loyalty_cards") -> "loyaltyHolder"
            value.contains("właściciel") || value.contains("współwłaściciel") -> if (documentType == "vehicle_registration") "vehicleOwner" else "accountOwner"
            value.contains("data pierwszej rejestracji") -> "vehicleFirstRegistration"
            value.contains("termin badania technicznego") -> "vehicleInspectionDue"
            value.contains("ubezpieczyciel") -> "insuranceProvider"
            value.contains("numer polisy") -> "insurancePolicyNumber"
            value.contains("ubezpieczony") -> "insuranceInsured"
            value.contains("zakres ochrony") || value.contains("zakres czynności objętych ochroną") -> "insuranceScope"
            value.contains("okres ochrony od") -> "insuranceStart"
            value.contains("okres ochrony do") -> "insuranceEnd"
            value.contains("suma gwarancyjna") -> "insuranceCoverageAmount"
            value.contains("wyłączenia") -> "insuranceExclusions"
            value.contains("data opłacenia składki") -> "insurancePremiumPaidDate"
            value.contains("podstawa delegowania") -> "missionBasis"
            value.contains("cel i zakres misji") -> "missionScope"
            value.contains("ubezpieczenie i osoba kontaktowa") -> "missionInsurance"
            value.contains("wizy") || value.contains("akredytacje") -> "missionPermits"
            value.contains("delegowany") -> "missionHolder"
            value.contains("numer decyzji") || value.contains("numer delegacji") -> "missionNumber"
            value.contains("funkcja") && documentType == "mission_travel" -> "missionRole"
            value.contains("organizacja") && documentType == "mission_travel" -> "missionOrganization"
            value.contains("państwo docelowe") -> if (documentType == "eu_education") "educationDestination" else "missionDestination"
            value.contains("numer dyplomu") || value.contains("numer świadectwa") -> "educationDiplomaNumber"
            value.contains("instytucja kształcąca") -> "educationInstitution"
            value.contains("poziom i czas kształcenia") || value.contains("poziom kształcenia") -> "educationLevel"
            value.contains("podstawa prawna") || value.contains("dyrektywa") -> "educationLegalBasis"
            value.contains("zakres potwierdzenia") -> "educationScope"
            value.contains("numer sprawy") -> if (documentType == "eu_education") "educationCaseNumber" else "disabilityCaseNumber"
            value.contains("numer zaświadczenia") -> "criminalRecordNumber"
            value.contains("zakres informacji") -> "criminalRecordScope"
            value.contains("punkt informacyjny") || value.contains("organ rejestrujący") -> "issuer"
            value.contains("kierunek") -> "studentProgramme"
            value.contains("wydział") -> "studentFaculty"
            value.contains("rok akademicki") -> "studentAcademicYear"
            value.contains("rok i semestr") -> "studentYear"
            value.contains("poziom studiów") -> "studentLevel"
            value.contains("profil") || value.contains("forma studiów") -> "studentProfile"
            value.contains("status uczestnictwa") -> "trainingStatus"
            value.contains("status studenta") -> "studentStatus"
            value.contains("status weryfikacji") || value == "status" || value.startsWith("status ") -> if (documentType.startsWith("insurance")) "insuranceStatus" else "status"
            value.contains("miejsce w rodzie") -> "familyRole"
            value.contains("nazwa rodu") || value.contains("linia") -> "familyName"
            value.contains("początek mandatu") -> "mpStart"
            value.contains("koniec mandatu") -> "mpEnd"
            value.contains("kadencj") -> "mpTerm"
            value.contains("okręg") -> "mpDistrict"
            value.contains("numer karty") -> when (documentType) {
                "loyalty", "loyalty_cards" -> "loyaltyNumber"
                "large_family" -> "largeFamilyNumber"
                "blood_donor" -> "bloodDonorNumber"
                "disability_card" -> "disabilityCardNumber"
                "ehic" -> "ehicNumber"
                else -> "documentNumber"
            }
            value.contains("typ karty") || value.startsWith("typ:") -> "largeFamilyType"
            value.contains("krs") -> "entityKrs"
            value.contains("nip") -> "entityNip"
            value.contains("regon") -> "entityRegon"
            value.contains("reprezent") || value.contains("zarząd") || value.contains("zarzad") -> "entityRepresentative"
            value.contains("imię") || value.contains("imie") -> if (documentType == "student") "studentNames" else "firstNames"
            value.contains("nazwisko") -> "lastName"
            value.contains("pesel") || value.contains("numer identyfikacyjny") -> "pesel"
            value.contains("data urodzenia") -> "birthDate"
            value.contains("data waż") || value.contains("ważna do") || value.contains("termin waż") || value.contains("okres obowiązywania") || value.contains("okres ochrony do") -> when (documentType) {
                "parliament" -> "mpEnd"
                "training" -> "trainingValidUntil"
                "student" -> "studentValidity"
                "identity" -> "idExpiryDate"
                "passport" -> "passportExpiryDate"
                "family" -> "familyExpiryDate"
                "disability" -> "disabilityValidity"
                "large_family" -> "largeFamilyExpiry"
                "disability_card" -> "disabilityCardExpiry"
                "ehic" -> "ehicExpiry"
                "insurance_vehicle", "insurance_professional", "insurance_private", "insurance_business" -> "insuranceEnd"
                else -> if (documentType.startsWith("church")) "churchValidity" else "expiryDate"
            }
            value.contains("data wyd") || value.contains("data sporządz") || value.contains("data sporząd") -> when (documentType) {
                "parliament" -> "mpCardIssueDate"
                "training" -> "trainingIssueDate"
                "student" -> "studentIssueDate"
                "identity" -> "idIssueDate"
                "passport" -> "passportIssueDate"
                "family" -> "familyIssueDate"
                "birth_extract", "marriage_extract", "death_extract" -> "civilIssueDate"
                "large_family" -> "largeFamilyIssueDate"
                "blood_donor" -> "bloodDonorIssueDate"
                "disability_card" -> "disabilityCardIssueDate"
                "ehic" -> "ehicIssueDate"
                "eu_education" -> "educationIssueDate"
                "criminal_record" -> "criminalRecordIssueDate"
                else -> if (documentType.startsWith("church")) "churchIssueDate" else "issueDate"
            }
            value.contains("data rozpoczęcia") -> if (documentType.startsWith("insurance")) "insuranceStart" else "missionStart"
            value.contains("data zakończenia") -> if (documentType.startsWith("insurance")) "insuranceEnd" else "missionEnd"
            value.contains("numer") || value.startsWith("nr ") -> when (documentType) {
                "parliament" -> "mpCardNumber"
                "training" -> "trainingCardNumber"
                "student" -> "studentCardNumber"
                "identity" -> "idNumber"
                "passport" -> "passportNumber"
                "family" -> "familyDocNumber"
                "birth_extract", "marriage_extract", "death_extract" -> "civilDocumentNumber"
                "large_family" -> "largeFamilyNumber"
                "blood_donor" -> "bloodDonorNumber"
                "disability_card" -> "disabilityCardNumber"
                "vehicle_registration" -> "vehicleDocumentNumber"
                "criminal_record" -> "criminalRecordNumber"
                "ehic" -> "ehicNumber"
                else -> if (documentType.startsWith("church")) "churchDocumentNumber" else "documentNumber"
            }
            value.contains("wystawc") || value.contains("organ wydaj") || value.contains("instytucja wydająca") || value.contains("urząd stanu cywilnego") -> when {
                documentType in setOf("birth_extract", "marriage_extract", "death_extract") -> "civilIssuer"
                documentType == "disability" -> "disabilityIssuerName"
                documentType.startsWith("professional") -> "professionalIssuer"
                documentType.startsWith("church") -> "churchIssuer"
                documentType == "parliament" -> "mpIssuer"
                else -> "issuer"
            }
            value.contains("kurs") -> "trainingCourseName"
            value.contains("kwalifikac") -> if (documentType.startsWith("professional")) "professionalTitle" else "trainingCourseName"
            value.contains("uczeln") || value.contains("student") -> "studentUniversity"
            value.contains("nazwa") || value.contains("firma") || value.contains("podmiot") -> when {
                documentType == "family" -> "familyName"
                documentType.startsWith("church") -> "churchRole"
                documentType == "mission_travel" -> "missionOrganization"
                else -> "entityName"
            }
            value.contains("posług") || value.contains("godnoś") -> "churchRole"
            value.contains("telefon") -> "contactPhone"
            value.contains("e-mail") || value.contains("email") -> "contactEmail"
            value.contains("adres") -> "contactAddress"
            value.contains("bank") -> "bankName"
            value.contains("rachun") || value.contains("iban") -> "accountNumber"
            value.contains("szczep") || value.contains("preparat") -> "vaccineName"
            value.contains("tytuł") -> "professionalTitle"
            value == "details" || value == "informacje dodatkowe" -> "details"
            else -> "custom:$label"
        }
    }
    val optionLabels = fieldOptions.toMap()
    val cardFields = values.entries.filter { it.value.isNotBlank() && it.key !in setOf("photo", "photoBase64") }.map { (key, value) ->
        val stableKey = stableFieldKey(key)
        // Preserve the source label when the editor supplied a human-readable
        // caption; use the canonical label only for raw profile keys.
        Triple(stableKey, optionLabels[key] ?: key, value)
    }
    val personHolder = values.entries.firstOrNull {
        it.key.contains("imię", true) || it.key.contains("imie", true) || it.key.contains("nazw", true) ||
            it.key.contains("posiadacz", true) || it.key.contains("osoba", true)
    }?.value.orEmpty()
    val holder = personHolder.ifBlank {
        values.entries.firstOrNull {
            it.key.contains("nazwa", true) || it.key.contains("firma", true) || it.key.contains("podmiot", true)
        }?.value.orEmpty().ifBlank { owner }
    }
    val subtitle = if (personHolder.isBlank() && holder.isNotBlank()) "DANE PODMIOTU" else owner
    val expiry = values.entries.firstOrNull {
        it.key.contains("ważn", true) || it.key.contains("do dnia", true) ||
            it.key.contains("obowiązywania", true) || it.key.contains("ochrony do", true) || it.key.contains("ważna do", true) || it.key.contains("expiry", true) || it.key.contains("validity", true)
    }?.value.orEmpty()
    val explicitlyInvalid = validity.contains("nieważ", true) || validity.contains("unvalid", true) ||
        validity.contains("utrac", true) || validity.contains("zwróc", true) ||
        validity.contains("expired", true) || validity.contains("invalid", true)
    val valid = !explicitlyInvalid && isCredentialValidByExpiry(expiry)
    val qrPayload = remember(title, values) { buildString { append("OWD|"); append(title); values.forEach { (key, value) -> append("|").append(key).append("=").append(value) } } }
    val qrBitmap = remember(qrPayload) { createDocumentQr(qrPayload) }

    if (settings.showCard) {
        UnifiedCredentialCard(
            documentKey = documentType,
            title = title,
            subtitle = subtitle,
            holderName = holder,
            fields = cardFields,
            settings = settings,
            photo = photo,
            validity = valid
        )
    } else {
        CredentialValidityTile(valid)
    }
    if (settings.showCard) {
        if (showReverse || settings.showReverse) {
            LegitimacyReverseSide(
                title = "$title — rewers",
                issuer = owner,
                number = values.entries.firstOrNull { it.key.contains("numer", true) || it.key.contains("number", true) }?.value.orEmpty(),
                validity = expiry,
                orientation = settings.orientation
            )
        } else if (qrBitmap != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(qrBitmap.asImageBitmap(), contentDescription = "Kod QR dokumentu",
                    modifier = Modifier.size(176.dp))
            }
        }
    }
}

@Composable
internal fun DocumentBrandAssetsScreen(onBack: () -> Unit, fixedTarget: String? = null, readOnly: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var assignments by remember { mutableStateOf(DocumentBrandStore.assignments(context)) }
    var owner by remember(fixedTarget) {
        mutableStateOf(if (fixedTarget == null) "Biblioteka użytkownika" else "legitymacja:$fixedTarget")
    }
    var kind by remember { mutableStateOf("Fotografia") }
    var label by remember { mutableStateOf("") }
    var assetSourceUrl by remember { mutableStateOf("") }
    var assetRightsBasis by remember { mutableStateOf("") }
    var assetAuthorizationReference by remember { mutableStateOf("") }
    var assetVerifiedBy by remember { mutableStateOf("") }
    var assetVersion by remember { mutableStateOf("1") }
    var assetEffectiveFrom by remember { mutableStateOf("") }
    var assetEffectiveUntil by remember { mutableStateOf("") }
    var assetPermittedKinds by remember { mutableStateOf("") }
    var assets by remember { mutableStateOf(DocumentBrandStore.list(context)) }
    var status by remember { mutableStateOf("") }
    var assetRevision by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var kindFilter by remember { mutableStateOf("Wszystkie") }
    var kindMenuExpanded by remember { mutableStateOf(false) }
    var uploadKindExpanded by remember { mutableStateOf(false) }
    val legitimacySettingsState = rememberLegitimacyPreviewSettings(fixedTarget ?: "asset-library")
    val availableKinds = DocumentBrandStore.assetKinds()
    var expandedAssetKinds by remember { mutableStateOf(emptySet<String>()) }
    val filteredAssets = assets.filter { asset ->
        (kindFilter == "Wszystkie" || asset.kind == kindFilter || documentBrandAssetParentGroup(asset.kind) == kindFilter) &&
            (search.isBlank() || listOf(asset.label, asset.owner, asset.kind, asset.file)
                .any { it.contains(search, ignoreCase = true) })
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val targetOwner = owner.trim().ifBlank { "Biblioteka użytkownika" }
            val rightsRecord = if (listOf(assetSourceUrl, assetRightsBasis, assetAuthorizationReference, assetVerifiedBy, assetEffectiveFrom, assetPermittedKinds).all { it.isBlank() }) "" else {
                JSONObject()
                    .put("owner", targetOwner)
                    .put("sourceUrl", assetSourceUrl.trim())
                    .put("rightsBasis", assetRightsBasis.trim())
                    .put("authorizationReference", assetAuthorizationReference.trim())
                    .put("verifiedBy", assetVerifiedBy.trim())
                    .put("version", assetVersion.trim())
                    .put("effectiveFrom", assetEffectiveFrom.trim())
                    .put("effectiveUntil", assetEffectiveUntil.trim())
                    .put("permittedKinds", JSONArray(assetPermittedKinds.split(",").map { it.trim() }.filter { it.isNotBlank() }))
                    .toString()
            }
            DocumentBrandStore.import(context, uri, targetOwner, kind, label, rightsRecord)
            assets = DocumentBrandStore.list(context)
            val imported = assets.lastOrNull { it.owner == targetOwner && it.kind == kind }
            if (fixedTarget != null && imported != null) {
                DocumentBrandStore.assign(context, fixedTarget, kind, imported.id)
                assignments = DocumentBrandStore.assignments(context)
                assetRevision++
            }
            status = if (fixedTarget == null) "Zapisano zasób w bibliotece."
                else "Zapisano zasób i przypisano go do wybranego dokumentu."
            label = ""
        }.onFailure { status = "Nie udało się zapisać pliku: ${it.message ?: "błąd"}" }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("‹  Powrót", color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 5.dp))
        Text(
            if (fixedTarget == null) "Biblioteka zasobów graficznych"
            else "Wygląd dokumentu: " + (documentBrandTargets.firstOrNull { it.first == fixedTarget }?.second ?: fixedTarget),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Centralna biblioteka zasobów dla wszystkich edytorów. Katalog obejmuje ikony wektorowe i rastrowe, tła, herby, godła, logotypy, pieczęcie, wzory podpisów, certyfikaty, flagi, załączniki tekstowe i pliki dodatkowe. Zasoby są przechowywane lokalnie i szyfrowane.",
            style = MaterialTheme.typography.bodySmall
        )
        if (fixedTarget == null && !readOnly) {
            CollapsibleGraphicSettingsSection("Katalog symboli instytucjonalnych") {
                InstitutionalSymbolCatalogPanel(context) { assets = DocumentBrandStore.list(context) }
            }
            CollapsibleGraphicSettingsSection("Biblioteka grafik wektorowych SVG") {
                InstitutionalSvgLibraryPanel(context) { assets = DocumentBrandStore.list(context) }
            }
        }
        if (fixedTarget != null && !readOnly) {
            Text("Dokument", fontWeight = FontWeight.SemiBold)
            Text(documentBrandTargets.firstOrNull { it.first == fixedTarget }?.second ?: fixedTarget,
                color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
        }

        if (!readOnly) {
        CollapsibleGraphicSettingsSection("Dodawanie zasobu") {
        OutlinedTextField(
            value = owner,
            onValueChange = { owner = it },
            label = { Text("Właściciel / zestaw (opcjonalnie)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Box {
            OutlinedButton(onClick = { uploadKindExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Rodzaj dodawanego zasobu: ${if (kind == "Wzór podpisu odręcznego") "Podpis odręczny" else kind}")
            }
            DropdownMenu(expanded = uploadKindExpanded, onDismissRequest = { uploadKindExpanded = false }) {
                availableKinds.forEach { assetKind ->
                    DropdownMenuItem(
                        text = { Text(if (assetKind == "Wzór podpisu odręcznego") "Podpis odręczny" else assetKind) },
                        onClick = { kind = assetKind; uploadKindExpanded = false }
                    )
                }
            }
        }
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Opis zasobu (opcjonalnie)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        CollapsibleGraphicSettingsSection("Pochodzenie i upoważnienie instytucjonalne") {
        Text("Uzupełnij na podstawie dokumentu zgody, oficjalnej publikacji lub warunków wykorzystania. Zakres użycia wpisz jako nazwy typów oddzielone przecinkami, np. Logo, Pieczęć, Znak wodny. Bez kompletnych danych zasób nie zostanie użyty w PDF.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(value = assetSourceUrl, onValueChange = { assetSourceUrl = it }, label = { Text("Oficjalne źródło HTTPS") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = assetRightsBasis, onValueChange = { assetRightsBasis = it }, label = { Text("Podstawa użycia / licencja / zgoda") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = assetAuthorizationReference, onValueChange = { assetAuthorizationReference = it }, label = { Text("Numer zgody / referencja publikacji") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = assetVerifiedBy, onValueChange = { assetVerifiedBy = it }, label = { Text("Osoba weryfikująca") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = assetVersion, onValueChange = { assetVersion = it }, label = { Text("Wersja zasobu") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = assetEffectiveFrom, onValueChange = { assetEffectiveFrom = it }, label = { Text("Obowiązuje od (RRRR-MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = assetEffectiveUntil, onValueChange = { assetEffectiveUntil = it }, label = { Text("Obowiązuje do (opcjonalnie, RRRR-MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = assetPermittedKinds, onValueChange = { assetPermittedKinds = it }, label = { Text("Dozwolone typy zasobów (oddziel przecinkami)") }, modifier = Modifier.fillMaxWidth())
        }
        Button(
            onClick = { picker.launch(arrayOf("image/*", "text/*", "application/pdf", "application/x-pkcs12", "application/pkix-cert", "application/octet-stream")) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Wybierz plik i zapisz zasób") }
        }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary)
        if (fixedTarget != null && !readOnly) {
            CollapsibleGraphicSettingsSection("Ustawienia wyglądu i zawartości dokumentu") {
            LegitimacyPreviewSettingsPanel(
                fixedTarget,
                legitimacySettingsState.value,
                onChange = { legitimacySettingsState.value = it },
                assetRevision = assetRevision
            )
            }
            CollapsibleGraphicSettingsSection("Przypisane zasoby") {
            val targetAssignments = assignments.filter { it.documentType == fixedTarget }
            if (targetAssignments.isEmpty()) {
                Text("Dokument korzysta obecnie z domyślnych zasobów.", style = MaterialTheme.typography.bodySmall)
            }
            targetAssignments.forEach { assignment ->
                val asset = assets.firstOrNull { it.id == assignment.assetId }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${assignment.kind}: ${asset?.label ?: "brak zasobu"}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        DocumentBrandStore.unassign(context, assignment.documentType, assignment.kind)
                        assignments = DocumentBrandStore.assignments(context)
                        assetRevision++
                    }) { Text("Odłącz") }
                }
            }
            }
        }

        CollapsibleGraphicSettingsSection("Biblioteka zasobów") {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Szukaj po nazwie, właścicielu lub typie") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Box {
            OutlinedButton(onClick = { kindMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Filtr kategorii: $kindFilter")
            }
            DropdownMenu(expanded = kindMenuExpanded, onDismissRequest = { kindMenuExpanded = false }) {
                (listOf("Wszystkie", "Herby / godła / logo", "Flagi", "Tła", "Ikony", "Pozostałe zasoby") + availableKinds).distinct().forEach { filter ->
                    DropdownMenuItem(
                        text = { Text(if (filter == "Wzór podpisu odręcznego") "Podpis odręczny" else filter) },
                        onClick = { kindFilter = filter; kindMenuExpanded = false }
                    )
                }
            }
        }
        Text("Znalezione zasoby: ${filteredAssets.size}", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (filteredAssets.isEmpty()) {
            Text("Brak zasobów spełniających kryteria. Zmień filtr lub dodaj nowy plik.",
                style = MaterialTheme.typography.bodySmall)
        }
        filteredAssets.groupBy { documentBrandAssetParentGroup(it.kind) }
            .toSortedMap(compareBy { group -> listOf("Herby / godła / logo", "Flagi", "Tła", "Ikony", "Pozostałe zasoby").indexOf(group).let { if (it < 0) 99 else it } })
            .forEach { (parentGroup, parentAssets) ->
                val parentExpanded = parentGroup in expandedAssetKinds
                MoreTileSurface {
                    Column {
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                expandedAssetKinds = if (parentExpanded) expandedAssetKinds.filterNot { it == parentGroup || it.startsWith("$parentGroup::") }.toSet()
                                    else expandedAssetKinds + parentGroup
                            }.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("$parentGroup · ${parentAssets.size}", modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface)
                            Text(if (parentExpanded) "⌃" else "⌄", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (parentExpanded) parentAssets.groupBy { it.kind }.toSortedMap().forEach { (assetKind, grouped) ->
                            val subgroupKey = "$parentGroup::$assetKind"
                            val expanded = subgroupKey in expandedAssetKinds
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    expandedAssetKinds = if (expanded) expandedAssetKinds - subgroupKey - assetKind
                                        else expandedAssetKinds + subgroupKey
                                }.padding(start = 22.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${documentBrandAssetSubgroup(assetKind)} · ${grouped.size}",
                                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold)
                                Text(if (expanded) "⌃" else "⌄", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (expanded) grouped.forEachIndexed { index, asset ->
                        val assetPreview = remember(asset.id) { DocumentBrandStore.preview(context, asset.id, asset) }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (assetPreview != null) {
                                val whiteTintedIcon = isWhiteTintedIconAssetKind(asset.kind)
                                Box(
                                    modifier = Modifier.size(64.dp).then(
                                        if (whiteTintedIcon) Modifier.background(
                                            MaterialTheme.colorScheme.inverseSurface,
                                            RoundedCornerShape(8.dp)
                                        ) else Modifier
                                    ).padding(if (whiteTintedIcon) 5.dp else 0.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        assetPreview.asImageBitmap(),
                                        contentDescription = asset.label,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit,
                                        colorFilter = if (whiteTintedIcon)
                                            androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.inverseOnSurface)
                                        else null
                                    )
                                }
                            } else {
                                Box(Modifier.size(64.dp).background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center) {
                                    Text("SVG / plik", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(asset.label, fontWeight = FontWeight.SemiBold)
                                Text("${asset.owner} · ${asset.kind}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (fixedTarget != null && !readOnly) {
                                        TextButton(onClick = {
                                            scope.launch {
                                                status = if (asset.file.startsWith("remote:")) "Pobieranie pełnej grafiki i weryfikacja pliku…" else "Przypisywanie zasobu…"
                                                runCatching {
                                                    if (asset.file.startsWith("remote:")) {
                                                        RemoteGraphicRepository.fullGraphicFile(context, asset.file.removePrefix("remote:"))
                                                    }
                                                    DocumentBrandStore.assign(context, fixedTarget, asset.kind, asset.id)
                                                }.onSuccess {
                                                    assignments = DocumentBrandStore.assignments(context)
                                                    assetRevision++
                                                    assets = DocumentBrandStore.list(context)
                                                    status = "Przypisano zasób. Pełna grafika jest dostępna także offline."
                                                }.onFailure {
                                                    status = "Nie udało się przypisać zasobu: ${it.message ?: "błąd"}"
                                                }
                                            }
                                        }) { Text("Przypisz") }
                                    }
                                    if (asset.file.startsWith("builtin:")) {
                                        Text("Wbudowany", color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(top = 10.dp))
                                    } else if (asset.file.startsWith("remote:")) {
                                        Text(
                                            if (RemoteGraphicRepository.cachedGraphicFile(context, asset.file.removePrefix("remote:")) != null) "Pełny plik pobrany — dostępny offline" else "Miniatura lokalna — pełny plik pobierany przy użyciu",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(top = 10.dp)
                                        )
                                    } else if (!readOnly) {
                                        TextButton(onClick = {
                                            DocumentBrandStore.delete(context, asset.id)
                                            assets = DocumentBrandStore.list(context)
                                            assignments = DocumentBrandStore.assignments(context)
                                        }) { Text("Usuń") }
                                    }
                                }
                            }
                        }
                        if (index < grouped.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
        Text(
            "Hologram i znak wodny są elementami graficznymi. Nie stanowią zabezpieczenia antyfałszerskiego ani urzędowego poświadczenia.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}

private data class DocumentPdfExportSnapshot(
    val title: String,
    val owner: String,
    val documentType: String,
    val values: Map<String, String>,
    val templateText: OfficialTemplateText?
)

@Composable
internal fun DocumentPdfExportButton(
    title: String,
    values: Map<String, String>,
    modifier: Modifier = Modifier,
    documentType: String = "official",
    ownerDefault: String = "",
    templateText: OfficialTemplateText? = null,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var owner by remember(title, ownerDefault) { mutableStateOf(ownerDefault) }
    var status by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<DocumentPdfExportSnapshot?>(null) }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val snapshot = pendingExport
        pendingExport = null
        if (uri == null) {
            exporting = false
        } else if (snapshot == null) {
            // A recreated screen must not write newer/different fields to an older picker result.
            exporting = false
            status = "Nie zachowano danych eksportu. Rozpocznij eksport ponownie."
        } else {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        DocumentPdfRenderer.write(context, uri, snapshot.title, snapshot.owner,
                            snapshot.documentType, snapshot.values, snapshot.templateText)
                    }
                    status = "Utworzono PDF. Plik można teraz podpisać obsługiwanym podpisem elektronicznym."
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status = "Eksport PDF nie powiódł się: " + (e.message ?: "błąd")
                } finally {
                    exporting = false
                }
            }
        }
    }
    OutlinedTextField(owner, { owner = it }, label = { Text("Zestaw identyfikacji podmiotu (nazwa)") },
        modifier = Modifier.fillMaxWidth())
    Button(onClick = {
        val snapshot = DocumentPdfExportSnapshot(title, owner, documentType, values.toMap(), templateText)
        pendingExport = snapshot
        exporting = true
        scope.launch {
            try {
                if (snapshot.documentType == CivicInterventionAgreementRenderer.DOCUMENT_ID) {
                    require(!snapshot.templateText?.text.isNullOrBlank()) {
                        "Brak pełnego tekstu porozumienia. Eksport jest niedostępny."
                    }
                }
                status = "Sprawdzanie przypisanych grafik i pobieranie pełnych plików…"
                DocumentBrandStore.ensureFullGraphicsForPdf(context, snapshot.documentType, snapshot.owner)
                status = "Grafiki gotowe. Wybierz miejsce zapisu PDF."
                create.launch(snapshot.title.replace(Regex("[^A-Za-z0-9_-]"), "_")
                    .take(50).ifBlank { "dokument" } + ".pdf")
            } catch (e: kotlinx.coroutines.CancellationException) {
                pendingExport = null
                exporting = false
                throw e
            } catch (e: Exception) {
                pendingExport = null
                exporting = false
                status = "Nie można przygotować PDF: " + (e.message ?: "błąd")
            }
        }
    }, modifier = modifier.fillMaxWidth(), enabled = enabled && !exporting) {
        Text(if (exporting) "Przygotowywanie…" else "Eksportuj dokument do PDF")
    }
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary)
}

private data class PdfBrandElement(val id:String,val x:Float,val y:Float,val width:Float,val height:Float)
private object PdfBrandLayout {
    val elements = listOf(
        PdfBrandElement("header",42f,28f,511f,112f),
        PdfBrandElement("flag",42f,35f,68f,34f),
        PdfBrandElement("crest",120f,27f,54f,54f),
        PdfBrandElement("logo",475f,30f,76f,68f),
        PdfBrandElement("seal",390f,669f,82f,82f),
        PdfBrandElement("signature",54f,714f,130f,28f)
    )
}
private fun drawPdfBrandImage(canvas:android.graphics.Canvas,bitmap:Bitmap,element:PdfBrandElement,paint:Paint) {
    val scale=minOf(element.width/bitmap.width.coerceAtLeast(1),element.height/bitmap.height.coerceAtLeast(1))
    val width=bitmap.width*scale
    val height=bitmap.height*scale
    val target=Rect(
        (element.x+(element.width-width)/2f).toInt(),
        (element.y+(element.height-height)/2f).toInt(),
        (element.x+(element.width+width)/2f).toInt(),
        (element.y+(element.height+height)/2f).toInt()
    )
    canvas.drawBitmap(bitmap,null,target,paint)
}
internal object DocumentPdfRenderer {
    fun write(context: Context, uri: Uri, title: String, owner: String, documentType: String,
              values: Map<String,String>, templateText: OfficialTemplateText? = null) {
        if (documentType == CivicInterventionAgreementRenderer.DOCUMENT_ID) {
            val document = requireNotNull(templateText) { "Brak pełnego tekstu porozumienia." }
            require(document.text.isNotBlank()) { "Pełny tekst porozumienia jest pusty." }
            writeTemplate(context, uri, title, owner, documentType, document)
            return
        }
        val pdf=PdfDocument()
        // Authority-issued originals are never reproduced by the app.
        val renderedTitle = pdfDocumentDisplayTitle(documentType, title)
        val pageW=595; val pageH=842; val margin=48f
        val body=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.rgb(35,48,60); textSize=10.5f; typeface=Typeface.create("sans-serif",Typeface.NORMAL) }
        val heading=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.rgb(20,45,78); textSize=19f; typeface=Typeface.create("sans-serif",Typeface.BOLD) }
        val small=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.rgb(95,108,120); textSize=8f }
        val line=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.rgb(210,220,230); strokeWidth=0.7f }
        val flag=DocumentBrandStore.authorizedImageForDocument(context,documentType,owner,"Flaga")
        val logo=DocumentBrandStore.authorizedImageForDocument(context,documentType,owner,"Logo")
        val crest=DocumentBrandStore.authorizedImageForDocument(context,documentType,owner,"Herb")
            ?: DocumentBrandStore.authorizedImageForDocument(context,documentType,owner,"Godło")
        val background=DocumentBrandStore.authorizedImageForDocument(context,documentType,owner,"Tło dokumentu")
        val watermark=DocumentBrandStore.authorizedImageForDocument(context,documentType,owner,"Znak wodny")
        val seal=DocumentBrandStore.authorizedImageForDocument(context,documentType,owner,"Pieczęć")
        var pageNo=0; var y=0f; var page: PdfDocument.Page?=null
        fun startPage() {
            pageNo++
            page=pdf.startPage(PdfDocument.PageInfo.Builder(pageW,pageH,pageNo).create())
            val canvas=page!!.canvas
            background?.let { canvas.drawBitmap(it,null,Rect(0,0,pageW,pageH),Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha=42 }) }
            watermark?.let { canvas.save(); canvas.rotate(-28f,pageW/2f,pageH/2f); canvas.drawBitmap(it,null,Rect(95,330,500,735),Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha=24 }); canvas.restore() }
            val header = PdfBrandLayout.elements.first { it.id == "header" }
            val flagElement = PdfBrandLayout.elements.first { it.id == "flag" }
            val crestElement = PdfBrandLayout.elements.first { it.id == "crest" }
            val logoElement = PdfBrandLayout.elements.first { it.id == "logo" }
            flag?.let { drawPdfBrandImage(canvas,it,flagElement,Paint(Paint.ANTI_ALIAS_FLAG)) }
            crest?.let { drawPdfBrandImage(canvas,it,crestElement,Paint(Paint.ANTI_ALIAS_FLAG)) }
            logo?.let { drawPdfBrandImage(canvas,it,logoElement,Paint(Paint.ANTI_ALIAS_FLAG)) }
            canvas.drawText(owner.ifBlank { "Dokument" },header.x,header.y+70f,small)
            canvas.drawText(renderedTitle,header.x,header.y+95f,heading)
            canvas.drawLine(header.x,header.y+105f,header.x+header.width,header.y+105f,line)
            y=header.y+128f
        }
        fun finishPage() {
            val c=page!!.canvas
            // The PDF contains blank attestation areas only. The issuer must apply
            // the actual signature and, where required, the seal after review.
            c.drawLine(margin,pageH-145f,pageW-margin,pageH-145f,line)
            c.drawText("Podpis osoby uprawnionej:",margin,pageH-115f,small)
            c.drawLine(margin,pageH-95f,250f,pageH-95f,line)
            c.drawText("Pieczęć — jeżeli wymagana:",300f,pageH-115f,small)
            if (seal != null) {
                c.drawBitmap(seal, null, Rect(300, pageH-110, 445, pageH-55), Paint(Paint.ANTI_ALIAS_FLAG))
            } else {
                c.drawRect(300f,pageH-105f,445f,pageH-55f,line)
            }
            c.drawText("Strona "+pageNo,margin,pageH-35f,small)
            pdf.finishPage(page!!)
        }
        startPage()
        val entries=values.filterValues { it.isNotBlank() }.entries.toList()
        entries.forEach { entry ->
            val label=entry.key
            val text=entry.value
            val labelPaint=Paint(body).apply { typeface=Typeface.create("sans-serif",Typeface.BOLD); color=android.graphics.Color.rgb(65,82,98) }
            if(y>pageH-180f) { finishPage(); startPage() }
            page!!.canvas.drawText(label.take(82),margin,y,labelPaint); y+=16f
            var rest=text
            while(rest.isNotEmpty()) {
                val available=(pageW-2*margin).toInt()
                val count=body.breakText(rest,true,available.toFloat(),null).coerceAtLeast(1)
                page!!.canvas.drawText(rest.substring(0,count),margin,y,body)
                rest=rest.substring(count).trimStart(); y+=14f
                if(y>pageH-180f && rest.isNotEmpty()) { finishPage(); startPage() }
            }
            y+=8f; page!!.canvas.drawLine(margin,y,pageW-margin,y,line); y+=14f
        }
        if(entries.isEmpty()) page!!.canvas.drawText("Brak wprowadzonych danych.",margin,y,body)
        finishPage()
        context.contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it) } ?: error("Nie można zapisać wybranego pliku PDF.")
        pdf.close()
    }

    /** Full agreement body, shared with both previews; no automatic signature/seal footer. */
    private fun writeTemplate(context: Context, uri: Uri, title: String, owner: String,
                              documentType: String, document: OfficialTemplateText) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 48
        val contentWidth = pageWidth - 2 * margin
        val contentBottom = pageHeight - 60
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(35, 48, 60)
            textSize = 11f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        fun layout(text: String, start: Int = 0, end: Int = text.length, textPaint: TextPaint = paint) =
            StaticLayout.Builder.obtain(text, start, end, textPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                .setLineSpacing(3f, 1f).setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).build()
        val text = document.text
        val body = layout(text)
        val titlePaint = TextPaint(paint).apply {
            textSize = 13f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val titleLayout = layout(pdfDocumentDisplayTitle(documentType, title), textPaint = titlePaint)
        val titleTop = 118
        val contentTop = maxOf(158, titleTop + titleLayout.height + 18)
        require(contentTop + paint.fontSpacing <= contentBottom) { "Nagłówek dokumentu jest zbyt długi." }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(95, 108, 120)
            textSize = 8f
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(210, 220, 230)
            strokeWidth = 0.7f
        }
        val flag = DocumentBrandStore.authorizedImageForDocument(context, documentType, owner, "Flaga")
        val logo = DocumentBrandStore.authorizedImageForDocument(context, documentType, owner, "Logo")
        val crest = DocumentBrandStore.authorizedImageForDocument(context, documentType, owner, "Herb")
            ?: DocumentBrandStore.authorizedImageForDocument(context, documentType, owner, "Godło")
        val background = DocumentBrandStore.authorizedImageForDocument(context, documentType, owner, "Tło dokumentu")
        val watermark = DocumentBrandStore.authorizedImageForDocument(context, documentType, owner, "Znak wodny")
        val pdf = PdfDocument()
        try {
            var startLine = 0
            var pageNo = 1
            while (startLine < body.lineCount) {
                val offset = body.getLineTop(startLine)
                var endLine = startLine + 1
                while (endLine < body.lineCount &&
                    body.getLineBottom(endLine) - offset <= contentBottom - contentTop) endLine++
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNo).create())
                val canvas = page.canvas
                background?.let {
                    canvas.drawBitmap(it, null, Rect(0, 0, pageWidth, pageHeight),
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 42 })
                }
                watermark?.let {
                    canvas.save()
                    canvas.rotate(-28f, pageWidth / 2f, pageHeight / 2f)
                    canvas.drawBitmap(it, null, Rect(95, 330, 500, 735),
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 24 })
                    canvas.restore()
                }
                fun drawAsset(bitmap: Bitmap?, id: String) {
                    bitmap?.let {
                        drawPdfBrandImage(canvas, it, PdfBrandLayout.elements.first { element -> element.id == id },
                            Paint(Paint.ANTI_ALIAS_FLAG))
                    }
                }
                drawAsset(flag, "flag")
                drawAsset(crest, "crest")
                drawAsset(logo, "logo")
                canvas.drawText(owner.ifBlank { "Dokument" }, margin.toFloat(), 98f, small)
                canvas.save()
                canvas.translate(margin.toFloat(), titleTop.toFloat())
                titleLayout.draw(canvas)
                canvas.restore()
                canvas.drawLine(margin.toFloat(), (contentTop - 12).toFloat(),
                    (pageWidth - margin).toFloat(), (contentTop - 12).toFloat(), line)

                // Draw only this page's character range. A clip of the full layout can
                // leave invisible text from other pages in an extractable PDF stream.
                val pageBody = layout(text, body.getLineStart(startLine), body.getLineEnd(endLine - 1))
                canvas.save()
                canvas.translate(margin.toFloat(), contentTop.toFloat())
                pageBody.draw(canvas)
                canvas.restore()
                canvas.drawLine(margin.toFloat(), (pageHeight - 49).toFloat(),
                    (pageWidth - margin).toFloat(), (pageHeight - 49).toFloat(), line)
                canvas.drawText("Strona $pageNo", margin.toFloat(), (pageHeight - 35).toFloat(), small)
                pdf.finishPage(page)
                startLine = endLine
                pageNo++
            }
            context.contentResolver.openOutputStream(uri, "wt")?.use { pdf.writeTo(it) }
                ?: error("Nie można zapisać wybranego pliku PDF.")
        } finally {
            pdf.close()
        }
    }
}
