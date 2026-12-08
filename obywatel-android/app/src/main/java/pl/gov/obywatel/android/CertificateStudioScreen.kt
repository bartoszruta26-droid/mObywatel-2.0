// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.File
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.webkit.WebView
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeParseException

private data class CertificateStandardProfile(
    val id: String,
    val title: String,
    val reference: String,
    val purpose: String,
    val limitation: String
)

private val certificateProfiles = listOf(
    CertificateStandardProfile("training", "Certyfikat ukończenia szkolenia", "Wzór własny",
        "Potwierdzenie udziału lub ukończenia szkolenia, kursu albo warsztatu.",
        "Wzór nie jest akredytacją, certyfikacją kompetencji ani poświadczeniem zgodności z normą."),
    CertificateStandardProfile("iso9001", "System zarządzania jakością", "ISO 9001",
        "Materiały szkoleniowe i potwierdzenie udziału w szkoleniu dotyczącym systemu zarządzania jakością.",
        "Nie potwierdza certyfikacji systemu zarządzania jakością organizacji."),
    CertificateStandardProfile("iso21001", "Organizacja edukacyjna", "ISO 21001",
        "Materiały szkoleniowe dotyczące systemów zarządzania organizacjami edukacyjnymi.",
        "Nie potwierdza zgodności ani certyfikacji organizacji edukacyjnej."),
    CertificateStandardProfile("iso17024", "Certyfikacja osób", "ISO/IEC 17024",
        "Odniesienie informacyjne dla programów certyfikacji osób.",
        "Ukończenie kursu nie stanowi certyfikacji osoby według ISO/IEC 17024."),
    CertificateStandardProfile("iso7101", "Jakość w ochronie zdrowia", "ISO 7101",
        "Materiały szkoleniowe dotyczące zarządzania jakością w ochronie zdrowia.",
        "Nie potwierdza certyfikacji placówki ani systemu zarządzania."),
    CertificateStandardProfile("iso13485", "Wyroby medyczne", "ISO 13485",
        "Materiały szkoleniowe dotyczące systemów jakości dla wyrobów medycznych.",
        "Nie potwierdza certyfikacji producenta, systemu ani wyrobu medycznego.")
)

private fun safeSvgText(value: String): String = value
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\"", "&quot;").replace("'", "&apos;")

/** Stałe stosy czcionek — nie przyjmujemy dowolnego CSS od użytkownika. */
internal fun certificateSvgFontStack(style: String): String = when (style) {
    "script" -> "'Dancing Script','Segoe Script','URW Chancery L','Noto Sans Symbols 2','Noto Sans',cursive"
    "serif" -> "Georgia,'Times New Roman','Noto Sans Symbols 2','Noto Sans',serif"
    "sans" -> "Arial,'Noto Sans','Noto Sans Symbols 2',sans-serif"
    "mono" -> "'DejaVu Sans Mono','Noto Sans Symbols 2',monospace"
    "calligraphy" -> "'URW Chancery L','Segoe Script','Noto Sans Symbols 2','Noto Sans',cursive"
    else -> throw IllegalArgumentException("Nieobsługiwany krój pisma.")
}

private fun requireCertificateText(value: String, field: String): String {
    require(value.any { !it.isWhitespace() }) { "Wpisz $field." }
    require(value.none { it.code < 0x20 }) { "Tekst zawiera niedozwolone znaki sterujące." }
    return value
}

internal fun makeTextSignatureSvg(name: String, color: String, fontStyle: String = "script"): ByteArray {
    val safeColor = SvgSafetyValidator.requireSafeHexColor(color)
    val safeName = safeSvgText(requireCertificateText(name.trim().take(90), "tekst podpisu"))
    val fontStack = certificateSvgFontStack(fontStyle)
    return """<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="340" viewBox="0 0 1200 340">
<defs>
  <linearGradient id="ink" x1="0" y1="0" x2="1" y2="1">
    <stop offset="0" stop-color="$safeColor"/>
    <stop offset=".52" stop-color="$safeColor" stop-opacity=".88"/>
    <stop offset="1" stop-color="$safeColor"/>
  </linearGradient>
</defs>
<rect width="1200" height="340" fill="none"/>
<path d="M90 250 C190 220 220 285 320 248 S470 226 545 248" fill="none" stroke="$safeColor" stroke-width="2.4" stroke-linecap="round" opacity=".72"/>
<text x="600" y="188" text-anchor="middle"
  font-family="$fontStack"
  font-size="118" font-style="italic" font-weight="500" letter-spacing="-3"
  fill="url(#ink)">$safeName</text>
<path d="M210 224 C350 300 540 275 700 226 C835 185 945 205 1040 244
         C1082 262 1114 251 1130 226
         M850 263 C940 293 1050 286 1110 267
         M180 230 C130 260 112 280 135 290 C156 299 183 279 194 262"
      fill="none" stroke="$safeColor" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/>
<path d="M105 115 C125 87 148 87 166 113 C145 109 132 121 128 141
         M1034 105 C1055 77 1084 78 1102 106 C1080 100 1062 114 1060 136"
      fill="none" stroke="$safeColor" stroke-width="2.2" stroke-linecap="round" opacity=".82"/>
<path d="M260 292 Q600 318 940 288" fill="none" stroke="$safeColor" stroke-width="1.5" stroke-linecap="round" opacity=".55"/>
<g fill="$safeColor" opacity=".8">
  <circle cx="225" cy="104" r="4"/><circle cx="975" cy="100" r="4"/>
  <path d="M190 86 l5 12 12 5 -12 5 -5 12 -5 -12 -12 -5 12 -5z"/>
  <path d="M1010 78 l5 12 12 5 -12 5 -5 12 -5 -12 -12 -5 12 -5z"/>
</g>
</svg>""".toByteArray(Charsets.UTF_8)
}


internal fun makeStampSvg(
    organization: String, centerText: String, identifier: String, color: String,
    shape: String = "circle", motif: String = "rosette", motifPosition: String = "center", distressed: Boolean = true, fontStyle: String = "serif"
): ByteArray {
    val safeColor = SvgSafetyValidator.requireSafeHexColor(color)
    val org = safeSvgText(organization.trim().take(70))
    val center = safeSvgText(centerText.trim().take(50))
    val number = safeSvgText(identifier.trim().take(40))
    val fontStack = certificateSvgFontStack(fontStyle)
    requireCertificateText(organization.trim().take(70), "nazwę organizacji")
    require(shape in setOf("circle", "oval", "rectangle"))
    require(motif in setOf("none", "rosette", "star", "leaf", "cross"))
    require(motifPosition in setOf("center", "side"))
    val frame = when (shape) {
        "oval" -> """<ellipse cx="360" cy="360" rx="310" ry="220" fill="none" stroke="$safeColor" stroke-width="4"/><ellipse cx="360" cy="360" rx="288" ry="198" fill="none" stroke="$safeColor" stroke-width="12"/><ellipse cx="360" cy="360" rx="268" ry="178" fill="none" stroke="$safeColor" stroke-width="2"/>"""
        "rectangle" -> """<rect x="48" y="190" width="624" height="340" rx="28" fill="none" stroke="$safeColor" stroke-width="4"/><rect x="66" y="208" width="588" height="304" rx="20" fill="none" stroke="$safeColor" stroke-width="12"/><rect x="88" y="230" width="544" height="260" rx="12" fill="none" stroke="$safeColor" stroke-width="2"/>"""
        else -> """<circle cx="360" cy="360" r="315" fill="none" stroke="$safeColor" stroke-width="4"/><circle cx="360" cy="360" r="294" fill="none" stroke="$safeColor" stroke-width="12"/><circle cx="360" cy="360" r="275" fill="none" stroke="$safeColor" stroke-width="2.5"/><circle cx="360" cy="360" r="238" fill="none" stroke="$safeColor" stroke-width="2" stroke-dasharray="2 9"/><circle cx="360" cy="360" r="205" fill="none" stroke="$safeColor" stroke-width="4"/>"""
    }
    val motifPath = when (motif) {
        "star" -> """<path d="M0 -62 L15 -18 62 -18 24 10 38 55 0 28 -38 55 -24 10 -62 -18 -15 -18Z"/>"""
        "leaf" -> """<path d="M-55 28 C-48 -45 28 -65 58 -58 C56 14 14 58 -55 28Z M-48 38 Q-5 -5 42 -45" fill="none" stroke-width="7"/>"""
        "cross" -> """<path d="M-17 -58 H17 V-17 H58 V17 H17 V58 H-17 V17 H-58 V-17 H-17Z"/>"""
        "rosette" -> """<path d="M0 -62 Q18 -32 48 -48 Q32 -18 62 0 Q32 18 48 48 Q18 32 0 62 Q-18 32 -48 48 Q-32 18 -62 0 Q-32 -18 -48 -48 Q-18 -32 0 -62Z"/>"""
        else -> ""
    }
    val motifX = if (motifPosition == "side" || shape != "circle") 555 else 360
    val motifScale = if (motifPosition == "side" || shape != "circle") 0.52 else 1.0
    val motifSvg = if (motif == "none") "" else """<g transform="translate($motifX 390) scale($motifScale)" fill="$safeColor" stroke="$safeColor" stroke-width="5">$motifPath</g>"""
    val centerSvg = when {
        motif == "none" -> """<text x="360" y="375" text-anchor="middle" font-family="$fontStack" font-size="38" font-weight="bold" fill="$safeColor">$center</text>"""
        motifPosition == "center" && shape == "circle" -> """<text x="360" y="265" text-anchor="middle" font-family="$fontStack" font-size="32" font-weight="bold" fill="$safeColor">$center</text>"""
        else -> """<text x="310" y="355" text-anchor="middle" font-family="$fontStack" font-size="30" font-weight="bold" fill="$safeColor">$center</text>"""
    }
    val sideSvg = ""
    val wearMask = if (!distressed) "" else buildString {
        append("""<mask id="inkWear" maskUnits="userSpaceOnUse" maskContentUnits="userSpaceOnUse" x="0" y="0" width="720" height="720"><rect width="720" height="720" fill="white"/>""")
        for (i in 0 until 110) {
            val x = (i * 73 + 29) % 650 + 35
            val y = (i * 131 + 17) % 650 + 35
            val radius = 1 + i % 4
            append("""<circle cx="$x" cy="$y" r="$radius" fill="black"/>""")
        }
        append("</mask>")
    }
    val maskAttribute = if (distressed) "mask=\"url(#inkWear)\" opacity=\"0.78\"" else ""
    val svg = """<svg xmlns="http://www.w3.org/2000/svg" width="720" height="720" viewBox="0 0 720 720">
<defs>$wearMask<path id="topArc" d="M 105,360 A 255,255 0 0 1 615,360"/><path id="bottomArc" d="M 615,360 A 255,255 0 0 1 105,360"/></defs>
<rect width="720" height="720" fill="none"/><g $maskAttribute>$frame
<text fill="$safeColor" font-family="$fontStack" font-size="27" font-weight="bold" letter-spacing="2"><textPath href="#topArc" startOffset="50%" text-anchor="middle">$org</textPath></text>
<text fill="$safeColor" font-family="$fontStack" font-size="20" font-weight="bold" letter-spacing="2"><textPath href="#bottomArc" startOffset="50%" text-anchor="middle">$number</textPath></text>
$motifSvg$centerSvg$sideSvg
<path d="M245 410 Q360 435 475 410" fill="none" stroke="$safeColor" stroke-width="2.5"/>
<text x="360" y="455" text-anchor="middle" font-family="sans-serif" font-size="13" letter-spacing="1" fill="$safeColor">WZÓR WŁASNY</text></g></svg>"""
    return svg.toByteArray(Charsets.UTF_8)
}




private val certificateAssetKinds = setOf(
    "Certyfikat", "Wzór podpisu odręcznego", "Podpis wektorowy (tekst)",
    "Pieczęć", "Pieczęć graficzna (własna)"
)

@Composable
internal fun CertificateStudioScreen(onBack: () -> Unit, onOpenDigitalCertificates: () -> Unit = {}) {
    val context = LocalContext.current
    val globalAppearanceSettings = rememberLegitimacyPreviewSettings(GLOBAL_LEGITIMACY_APPEARANCE_KEY)
    var assets by remember { mutableStateOf<List<BrandAsset>>(emptyList()) }
    val assetRefreshScope = rememberCoroutineScope()
    fun refreshAssets() {
        assetRefreshScope.launch {
            val loadedAssets = withContext(Dispatchers.IO) {
                DocumentBrandStore.list(context).filter { it.kind in certificateAssetKinds }
            }
            assets = loadedAssets
        }
    }
    LaunchedEffect(context) { refreshAssets() }
    var section by rememberSaveable { mutableStateOf("generator") }
    BackHandler(enabled = section in setOf("appearance", "legitimacy", "certificateAppearance")) {
        section = if (section == "appearance") "generator" else "appearance"
    }
    var status by remember { mutableStateOf("") }
    var previewSvg by remember { mutableStateOf<String?>(null) }
    var previewTitle by remember { mutableStateOf("") }
    var previewFileName by remember { mutableStateOf("grafika.svg") }
    var previewPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var previewPdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var issuer by remember { mutableStateOf("") }
    var recipient by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("") }
    var issueDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var number by remember { mutableStateOf("") }
    var signatory by remember { mutableStateOf("") }
    var standardId by remember { mutableStateOf("training") }
    var standardMenu by remember { mutableStateOf(false) }
    var importKind by remember { mutableStateOf("Certyfikat") }
    var importMenu by remember { mutableStateOf(false) }
    var resourceName by remember { mutableStateOf("") }
    var resourceOwner by remember { mutableStateOf("Biblioteka użytkownika") }
    var editAsset by remember { mutableStateOf<BrandAsset?>(null) }
    var editLabel by remember { mutableStateOf("") }
    var editOwner by remember { mutableStateOf("") }
    var editRights by remember { mutableStateOf("") }
    var editVersion by remember { mutableStateOf("1") }
    var deleteAsset by remember { mutableStateOf<BrandAsset?>(null) }
    var exportAsset by remember { mutableStateOf<BrandAsset?>(null) }
    var signatureId by remember { mutableStateOf("") }
    var stampId by remember { mutableStateOf("") }
    var signatureMenu by remember { mutableStateOf(false) }
    var stampMenu by remember { mutableStateOf(false) }

    var signatureText by remember { mutableStateOf("") }
    var signatureColor by remember { mutableStateOf("#183A63") }
    var signatureFont by remember { mutableStateOf("script") }
    var signatureFontMenu by remember { mutableStateOf(false) }
    var stampShape by remember { mutableStateOf("circle") }
    var stampShapeMenu by remember { mutableStateOf(false) }
    var stampMotif by remember { mutableStateOf("rosette") }
    var stampMotifMenu by remember { mutableStateOf(false) }
    var stampMotifPosition by remember { mutableStateOf("center") }
    var stampPositionMenu by remember { mutableStateOf(false) }
    var stampDistressed by remember { mutableStateOf(true) }
    var stampFont by remember { mutableStateOf("serif") }
    var stampFontMenu by remember { mutableStateOf(false) }
    var stampOrganization by remember { mutableStateOf("") }
    var stampCenter by remember { mutableStateOf("PIECZĘĆ") }
    var stampNumber by remember { mutableStateOf("") }
    var stampColor by remember { mutableStateOf("#244B75") }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching {
            DocumentBrandStore.import(context, uri, resourceOwner.trim().ifBlank { "Biblioteka użytkownika" },
                importKind, resourceName.trim().ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: importKind })
            refreshAssets()
            status = "Dodano zasób do biblioteki."
            resourceName = ""
        }.onFailure { status = "Import nie powiódł się: ${it.message ?: "błąd"}" }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val asset = exportAsset
        val diagnosticStartedAt = android.os.SystemClock.elapsedRealtime()
        if (uri != null && asset != null) runCatching {
            val bytes = DocumentBrandStore.fileBytes(context, asset.id, asset)
                ?: error("Nie można odczytać pliku zasobu.")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Nie można zapisać wybranego pliku.")
            ActivityHistoryStore.record(context, "Import i eksport", "Wyeksportowano zasób graficzny")
            ActivityDiagnostics.record(context, "certificate.assets", "Eksport zasobu graficznego", "Powodzenie",
                android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt)
            status = "Wyeksportowano: ${asset.label}"
        }.onFailure {
            ActivityHistoryStore.record(context, "Import i eksport", "Eksport zasobu graficznego", outcome = "Błąd")
            ActivityDiagnostics.record(context, "certificate.assets", "Eksport zasobu graficznego", "Błąd",
                android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, it)
            status = "Eksport nie powiódł się: ${it.message ?: "błąd"}"
        }
        exportAsset = null
    }
    val previewSavePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { uri ->
        val svg = previewSvg
        if (uri != null && !svg.isNullOrBlank()) runCatching {
            val bytes = svg.toByteArray(Charsets.UTF_8)
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Nie można zapisać wybranego pliku.")
            DocumentBrandStore.importBytes(context, "Grafiki własne",
                if (previewTitle.contains("pieczęć", ignoreCase = true)) "Pieczęć graficzna (własna)" else "Podpis wektorowy (tekst)",
                previewTitle, bytes, rights = "Grafika SVG wygenerowana lokalnie przez użytkownika.", mimeType = "image/svg+xml")
            refreshAssets()
            ActivityHistoryStore.record(context, "Dokumenty", "Zapisano grafikę SVG: $previewTitle")
            status = "Zapisano grafikę SVG i dodano kopię do biblioteki zasobów."
        }.onFailure { status = "Nie udało się zapisać grafiki: ${it.message ?: "błąd"}" }
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val diagnosticStartedAt = android.os.SystemClock.elapsedRealtime()
        val pdfBytes = previewPdfBytes
        if (uri != null && pdfBytes != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(pdfBytes) }
                ?: error("Nie można zapisać wybranego pliku PDF.")
            DocumentBrandStore.importBytes(context, issuer.ifBlank { "Wystawca" }, "Certyfikat",
                "Certyfikat — ${recipient.take(48)} — ${course.take(55)}", pdfBytes,
                rights = "Wygenerowany lokalnie dokument PDF; zatwierdzenie i podpis należą do wystawcy.",
                mimeType = "application/pdf")
            refreshAssets()
            ActivityHistoryStore.record(context, "Dokumenty", "Zapisano certyfikat PDF")
            ActivityDiagnostics.record(context, "certificate.pdf", "Zapis certyfikatu PDF", "Powodzenie",
                android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt)
            status = "Zapisano PDF i dodano kopię do biblioteki."
        }.onFailure {
            ActivityHistoryStore.record(context, "Dokumenty", "Zapis certyfikatu PDF", outcome = "Błąd")
            ActivityDiagnostics.record(context, "certificate.pdf", "Zapis certyfikatu PDF", "Błąd",
                android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, it)
            status = "Nie udało się zapisać PDF: ${it.message ?: "błąd"}"
        }
    }

    // Full-screen appearance routes must not inherit the studio's vertical scroll constraints.
    if (section == "appearance") {
        DefaultDocumentAppearanceSettingsScreen(
            onBack = { section = "generator" },
            onOpenLegitimacy = { section = "legitimacy" },
            onOpenCertificate = { section = "certificateAppearance" }
        )
        return
    }
    if (section == "certificateAppearance") {
        CertificateAppearanceSettingsScreen(onBack = { section = "appearance" })
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("‹  Powrót", color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 5.dp))
        Text("Certyfikaty", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Pracownia certyfikatów, baza wzorów, podpisów graficznych i pieczęci.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val certificateTabs = listOf("generator" to "Generator", "resources" to "Baza", "signatures" to "Podpisy", "appearance" to "Wygląd", "signature" to "TXT → SVG", "stamp" to "Pieczęć", "x509" to "X.509")
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val minimumTabWidth = 112.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            val rowWidth = maxOf(maxWidth, minimumTabWidth * certificateTabs.size)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                SingleChoiceSegmentedButtonRow(Modifier.width(rowWidth)) {
                    certificateTabs.forEachIndexed { index, item ->
                        SegmentedButton(section == item.first, { section = item.first; previewSvg = null },
                            SegmentedButtonDefaults.itemShape(index, certificateTabs.size),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                .testTag("certificate-tab-${item.first}"),
                            icon = {}) {
                            Text(item.second, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        when (section) {
            "generator" -> {
                CollapsibleGraphicSettingsSection("Rodzaj i dane certyfikatu") {
                Box {
                    OutlinedButton(onClick = { standardMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        val p = certificateProfiles.first { it.id == standardId }
                        Text("${p.title} · ${p.reference}")
                    }
                    DropdownMenu(standardMenu, { standardMenu = false }) {
                        certificateProfiles.forEach { p ->
                            DropdownMenuItem(text = { Text("${p.title} — ${p.reference}") },
                                onClick = { standardId = p.id; standardMenu = false; previewPdfBytes = null; previewPdfBitmap = null })
                        }
                    }
                }
                val profile = certificateProfiles.first { it.id == standardId }
                Text(profile.purpose, style = MaterialTheme.typography.bodySmall)
                Text(profile.limitation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                OutlinedTextField(issuer, { issuer = it; previewPdfBytes = null; previewPdfBitmap = null }, label = { Text("Wystawca / organizacja") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(recipient, { recipient = it; previewPdfBytes = null; previewPdfBitmap = null }, label = { Text("Imię i nazwisko odbiorcy") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(course, { course = it; previewPdfBytes = null; previewPdfBitmap = null }, label = { Text("Nazwa szkolenia / potwierdzenia") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(scope, { scope = it; previewPdfBytes = null; previewPdfBitmap = null }, label = { Text("Program / efekty uczenia się") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(hours, { hours = it; previewPdfBytes = null; previewPdfBitmap = null }, label = { Text("Liczba godzin (opcjonalnie)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(issueDate, { issueDate = it; previewPdfBytes = null; previewPdfBitmap = null }, label = { Text("Data wydania (RRRR-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(number, { number = it; previewPdfBytes = null; previewPdfBitmap = null }, label = { Text("Numer / identyfikator certyfikatu") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(signatory, { signatory = it; previewPdfBytes = null; previewPdfBitmap = null }, label = { Text("Osoba upoważniona do podpisu") }, modifier = Modifier.fillMaxWidth())
                }
                CollapsibleGraphicSettingsSection("Podpis i pieczęć") {
                Box {
                    OutlinedButton(onClick = { signatureMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Podpis graficzny: " + (assets.firstOrNull { it.id == signatureId }?.label ?: "brak"))
                    }
                    DropdownMenu(signatureMenu, { signatureMenu = false }) {
                        DropdownMenuItem(text = { Text("Bez podpisu graficznego") }, onClick = { signatureId = ""; signatureMenu = false; previewPdfBytes = null; previewPdfBitmap = null })
                        assets.filter { it.kind in setOf("Wzór podpisu odręcznego", "Podpis wektorowy (tekst)") }.forEach { a ->
                            DropdownMenuItem(text = { Text(a.label) }, onClick = { signatureId = a.id; signatureMenu = false; previewPdfBytes = null; previewPdfBitmap = null })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { stampMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Pieczęć graficzna: " + (assets.firstOrNull { it.id == stampId }?.label ?: "brak"))
                    }
                    DropdownMenu(stampMenu, { stampMenu = false }) {
                        DropdownMenuItem(text = { Text("Bez pieczęci") }, onClick = { stampId = ""; stampMenu = false; previewPdfBytes = null; previewPdfBitmap = null })
                        assets.filter { it.kind in setOf("Pieczęć", "Pieczęć graficzna (własna)") }.forEach { a ->
                            DropdownMenuItem(text = { Text(a.label) }, onClick = { stampId = a.id; stampMenu = false; previewPdfBytes = null; previewPdfBitmap = null })
                        }
                    }
                }
                }
                Button(onClick = { runCatching {
                    val profile = certificateProfiles.first { it.id == standardId }
                    val bytes = renderCertificatePdf(context, profile, issuer, recipient, course, scope,
                        hours, issueDate, number, signatory, signatureId, stampId)
                    previewPdfBytes = bytes
                    previewPdfBitmap = renderCertificatePdfPreview(context, bytes)
                    status = "Wygenerowano podgląd certyfikatu PDF. Zapis jest dostępny osobno."
                }.onFailure { status = "Nie udało się wygenerować podglądu PDF: ${it.message ?: "błąd"}" } },
                    enabled = issuer.isNotBlank() && recipient.isNotBlank() && course.isNotBlank() &&
                        runCatching { LocalDate.parse(issueDate) }.isSuccess,
                    modifier = Modifier.fillMaxWidth()) { Text("Generuj podgląd certyfikatu PDF") }
                OutlinedButton(onClick = onOpenDigitalCertificates, modifier = Modifier.fillMaxWidth()) {
                    Text("Certyfikaty cyfrowe i podpisy elektroniczne")
                }
            }
            "legitimacy" -> {
                TextButton(onClick = { section = "appearance" }) { Text("‹  Powrót do wyglądu dokumentów") }
                LegitimacyPreviewSettingsPanel(
                    documentKey = GLOBAL_LEGITIMACY_APPEARANCE_KEY,
                    settings = globalAppearanceSettings.value,
                    onChange = { globalAppearanceSettings.value = it },
                    showCredentialPreview = false
                )
            }
            "signatures" -> {
                Text("Podpisy do zaświadczeń", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Zarządzaj zaszyfrowanymi podpisami graficznymi i wybieraj wzór do wykorzystania w dokumentach.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CollapsibleGraphicSettingsSection("Zarządzanie podpisami") { CertificateSignaturesManager() }
            }
            "x509" -> X509CertificatePanel()
            "resources" -> {
                Text("Baza zasobów", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Zasoby przechowywane są w istniejącym szyfrowanym magazynie aplikacji. Dołączaj własne wzory PDF i grafiki SVG, PNG, JPEG lub WebP.",
                    style = MaterialTheme.typography.bodySmall)
                CollapsibleGraphicSettingsSection("Dodawanie zasobów") {
                Box {
                    OutlinedButton(onClick = { importMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Rodzaj zasobu: $importKind") }
                    DropdownMenu(importMenu, { importMenu = false }) {
                        certificateAssetKinds.forEach { kind ->
                            DropdownMenuItem(text = { Text(kind) }, onClick = { importKind = kind; importMenu = false })
                        }
                    }
                }
                OutlinedTextField(resourceName, { resourceName = it }, label = { Text("Nazwa zasobu") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(resourceOwner, { resourceOwner = it }, label = { Text("Właściciel / organizacja") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { importPicker.launch(arrayOf("image/svg+xml", "image/png", "image/jpeg", "image/webp", "application/pdf", "application/pkix-cert", "application/x-x509-ca-cert", "application/x-pem-file", "application/xml", "text/xml", "text/plain", "application/octet-stream")) },
                    modifier = Modifier.fillMaxWidth()) { Text("Dodaj zasób z pliku") }
                }
                CollapsibleGraphicSettingsSection("Biblioteka zasobów") {
                assets.forEach { asset ->
                    MoreTileSurface {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            val preview = remember(asset.id) { DocumentBrandStore.preview(context, asset.id, asset) }
                            if (preview != null) Image(preview.asImageBitmap(), contentDescription = asset.label, modifier = Modifier.size(52.dp))
                            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                Text(asset.label, fontWeight = FontWeight.SemiBold)
                                Text("${asset.kind} · ${asset.owner} · v${asset.version}", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = {
                                exportAsset = asset
                                val baseName = asset.label.lowercase()
                                    .replace(Regex("[^a-z0-9ąćęłńóśźż_-]+"), "-")
                                    .trim('-').take(48).ifBlank { "zasob" }
                                val extension = when {
                                    asset.mimeType == "application/pdf" -> ".pdf"
                                    asset.file.contains(".svg") || asset.mimeType == "image/svg+xml" -> ".svg"
                                    asset.mimeType == "image/png" -> ".png"
                                    asset.mimeType == "image/jpeg" -> ".jpg"
                                    asset.mimeType == "image/webp" -> ".webp"
                                    asset.mimeType == "application/pkix-cert" || asset.mimeType == "application/x-x509-ca-cert" -> ".cer"
                                    asset.mimeType == "application/x-pem-file" || asset.mimeType == "text/plain" && asset.kind == "Certyfikat" -> ".pem"
                                    asset.mimeType == "application/xml" || asset.mimeType == "text/xml" -> ".xml"
                                    asset.kind == "Certyfikat" -> ".cer"
                                    else -> ".bin"
                                }
                                exportPicker.launch(baseName + extension)
                            }) { Text("Eksportuj") }
                            TextButton(onClick = {
                                editAsset = asset; editLabel = asset.label; editOwner = asset.owner
                                editRights = asset.rights; editVersion = asset.version.toString()
                            }, enabled = !asset.file.startsWith("builtin:") && !asset.file.startsWith("resource:")) { Text("Edytuj") }
                            TextButton(onClick = { deleteAsset = asset },
                                enabled = !asset.file.startsWith("builtin:") && !asset.file.startsWith("resource:")) { Text("Usuń") }
                        }
                    }
                }
                }
            }
            "signature" -> {
                Text("Generator tekstu do wektorowego SVG", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(signatureText, { signatureText = it; previewSvg = null }, label = { Text("Imię, nazwisko lub tekst") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(signatureColor, { signatureColor = it; previewSvg = null }, label = { Text("Kolor #RRGGBB") }, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { signatureFontMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Krój podpisu: " + mapOf("script" to "Odręczny", "calligraphy" to "Kaligraficzny", "serif" to "Szeryfowy", "sans" to "Bezszeryfowy", "mono" to "Maszynowy")[signatureFont])
                    }
                    DropdownMenu(signatureFontMenu, { signatureFontMenu = false }) {
                        listOf("script" to "Odręczny", "calligraphy" to "Kaligraficzny", "serif" to "Szeryfowy", "sans" to "Bezszeryfowy", "mono" to "Maszynowy").forEach { (id, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { signatureFont = id; signatureFontMenu = false; previewSvg = null })
                        }
                    }
                }
                Text("To wektorowa grafika tekstowa. Nie jest odręcznym podpisem ani podpisem elektronicznym.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { runCatching {
                    val svg = makeTextSignatureSvg(signatureText, signatureColor, signatureFont)
                    previewSvg = svg.toString(Charsets.UTF_8)
                    previewTitle = "Podpis — ${signatureText.take(45)}"
                    previewFileName = "podpis-${signatureText.trim().lowercase().replace(Regex("[^a-z0-9ąćęłńóśźż]+"), "-").trim('-').take(32).ifBlank { "wlasny" }}.svg"
                    status = "Grafika wygenerowana. Sprawdź podgląd; zapis wymaga osobnego działania."
                }.onFailure { status = it.message ?: "Nie udało się wygenerować podpisu." } },
                    enabled = signatureText.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Generuj podgląd SVG") }
            }
            "stamp" -> {
                Text("Generator własnej pieczęci graficznej", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(stampOrganization, { stampOrganization = it; previewSvg = null }, label = { Text("Nazwa organizacji") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(stampCenter, { stampCenter = it; previewSvg = null }, label = { Text("Tekst środkowy") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(stampNumber, { stampNumber = it; previewSvg = null }, label = { Text("Numer / identyfikator") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(stampColor, { stampColor = it; previewSvg = null }, label = { Text("Kolor #RRGGBB") }, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { stampShapeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Kształt: " + mapOf("circle" to "Okrągły", "oval" to "Owalny", "rectangle" to "Prostokątny")[stampShape])
                    }
                    DropdownMenu(stampShapeMenu, { stampShapeMenu = false }) {
                        listOf("circle" to "Okrągły", "oval" to "Owalny", "rectangle" to "Prostokątny").forEach { (id, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { stampShape = id; stampShapeMenu = false; previewSvg = null })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { stampMotifMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Ornament: " + mapOf("none" to "Bez ornamentu", "rosette" to "Rozeta", "star" to "Gwiazda", "leaf" to "Liść", "cross" to "Krzyż")[stampMotif])
                    }
                    DropdownMenu(stampMotifMenu, { stampMotifMenu = false }) {
                        listOf("none" to "Bez ornamentu", "rosette" to "Rozeta", "star" to "Gwiazda", "leaf" to "Liść", "cross" to "Krzyż").forEach { (id, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { stampMotif = id; stampMotifMenu = false; previewSvg = null })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { stampPositionMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Położenie ornamentu: " + mapOf("center" to "Środek", "side" to "Bok")[stampMotifPosition])
                    }
                    DropdownMenu(stampPositionMenu, { stampPositionMenu = false }) {
                        listOf("center" to "Środek", "side" to "Bok").forEach { (id, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { stampMotifPosition = id; stampPositionMenu = false; previewSvg = null })
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { stampFontMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Krój pieczęci: " + mapOf("script" to "Odręczny", "calligraphy" to "Kaligraficzny", "serif" to "Szeryfowy", "sans" to "Bezszeryfowy", "mono" to "Maszynowy")[stampFont])
                    }
                    DropdownMenu(stampFontMenu, { stampFontMenu = false }) {
                        listOf("script" to "Odręczny", "calligraphy" to "Kaligraficzny", "serif" to "Szeryfowy", "sans" to "Bezszeryfowy", "mono" to "Maszynowy").forEach { (id, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { stampFont = id; stampFontMenu = false; previewSvg = null })
                        }
                    }
                }
                OutlinedButton(onClick = { stampDistressed = !stampDistressed; previewSvg = null }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (stampDistressed) "Efekt tuszu: postarzana odbitka" else "Efekt tuszu: czysta odbitka")
                }
                Text("Generator tworzy własny wzór graficzny SVG, nie odtwarza pieczęci urzędowych, państwowych ani notarialnych.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { runCatching {
                    val svg = makeStampSvg(stampOrganization, stampCenter, stampNumber, stampColor, stampShape, stampMotif, stampMotifPosition, stampDistressed, stampFont)
                    previewSvg = svg.toString(Charsets.UTF_8)
                    previewTitle = "Pieczęć — ${stampOrganization.take(45)}"
                    previewFileName = "pieczec-${stampOrganization.trim().lowercase().replace(Regex("[^a-z0-9ąćęłńóśźż]+"), "-").trim('-').take(32).ifBlank { "wlasna" }}.svg"
                    status = "Grafika wygenerowana. Sprawdź podgląd; zapis wymaga osobnego działania."
                }.onFailure { status = it.message ?: "Nie udało się wygenerować pieczęci." } },
                    enabled = stampOrganization.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Generuj podgląd SVG") }
            }
        }
        if (previewPdfBitmap != null && section == "generator") {
            MoreTileSurface {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Podgląd wygenerowanego certyfikatu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Image(previewPdfBitmap!!.asImageBitmap(), contentDescription = "Podgląd certyfikatu PDF",
                        modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp))
                    Button(onClick = { pdfPicker.launch("certyfikat-${number.ifBlank { "wzor" }}.pdf") },
                        modifier = Modifier.fillMaxWidth()) { Text("Zapisz certyfikat PDF") }
                    Text("Plik PDF zostanie zapisany dopiero po wybraniu przycisku. Zapisywana jest wersja widoczna w podglądzie.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (previewSvg != null && section in setOf("signature", "stamp")) {
            MoreTileSurface {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Podgląd wygenerowanej grafiki", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(previewTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val svgData = android.util.Base64.encodeToString(previewSvg!!.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                        factory = { viewContext -> WebView(viewContext).apply {
                            settings.javaScriptEnabled = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.domStorageEnabled = false
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        } },
                        update = { webView ->
                            webView.loadDataWithBaseURL(null,
                                "<html><head><meta name='viewport' content='width=device-width, initial-scale=1'></head><body style='margin:0;background:#fff;display:flex;align-items:center;justify-content:center;min-height:100vh'><img style='max-width:100%;max-height:100vh;object-fit:contain' src='data:image/svg+xml;base64,$svgData'></body></html>",
                                "text/html", "UTF-8", null)
                        }
                    )
                    Button(onClick = { previewSavePicker.launch(previewFileName) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Zapisz grafikę")
                    }
                    Text("Podgląd nie zapisuje pliku. Zapis następuje dopiero po wybraniu przycisku powyżej.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }

    editAsset?.let { asset ->
        AlertDialog(onDismissRequest = { editAsset = null }, title = { Text("Edycja zasobu") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(editLabel, { editLabel = it }, label = { Text("Nazwa") })
                OutlinedTextField(editOwner, { editOwner = it }, label = { Text("Właściciel / organizacja") })
                OutlinedTextField(editVersion, { editVersion = it }, label = { Text("Wersja") })
                OutlinedTextField(editRights, { editRights = it }, label = { Text("Źródło / prawa") }, minLines = 2)
            } },
            confirmButton = { TextButton(onClick = { runCatching {
                val bytes = DocumentBrandStore.fileBytes(context, asset.id, asset) ?: error("Nie można odczytać zasobu.")
                DocumentBrandStore.importBytes(context, editOwner, asset.kind, editLabel, bytes,
                    rights = editRights, version = editVersion.toIntOrNull()?.coerceAtLeast(1) ?: asset.version,
                    createdAt = asset.createdAt, mimeType = asset.mimeType, assetId = asset.id)
                refreshAssets()
                status = "Zaktualizowano zasób."; editAsset = null
            }.onFailure { status = "Błąd edycji: ${it.message ?: "błąd"}" } }) { Text("Zapisz") } },
            dismissButton = { TextButton(onClick = { editAsset = null }) { Text("Anuluj") } })
    }
    deleteAsset?.let { asset ->
        AlertDialog(onDismissRequest = { deleteAsset = null }, title = { Text("Usunąć zasób?") },
            text = { Text("Usunięcie jest trwałe. Zasób może być używany w innych dokumentach.") },
            confirmButton = { TextButton(onClick = {
                DocumentBrandStore.delete(context, asset.id)
                refreshAssets()
                if (signatureId == asset.id) signatureId = ""
                if (stampId == asset.id) stampId = ""
                deleteAsset = null; status = "Usunięto zasób."
            }) { Text("Usuń") } },
            dismissButton = { TextButton(onClick = { deleteAsset = null }) { Text("Anuluj") } })
    }
}

private fun renderCertificatePdf(
    context: Context, profile: CertificateStandardProfile,
    issuer: String, recipient: String, course: String, scope: String,
    hours: String, issueDate: String, number: String, signatory: String,
    signatureId: String, stampId: String
): ByteArray {
    val pdf = PdfDocument()
    return try {
        val width = 842
        val height = 595
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
        val canvas = page.canvas
        val navy = android.graphics.Color.rgb(24, 53, 83)
        val gold = android.graphics.Color.rgb(174, 137, 65)
        val ink = android.graphics.Color.rgb(38, 48, 58)
        val muted = android.graphics.Color.rgb(92, 104, 116)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawRect(24f, 24f, width - 24f, height - 24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; style = Paint.Style.STROKE; strokeWidth = 3f })
        canvas.drawRect(34f, 34f, width - 34f, height - 34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; style = Paint.Style.STROKE; strokeWidth = 0.8f })
        fun centered(text: String, y: Float, size: Float, color: Int, bold: Boolean = false) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color; textSize = size; textAlign = Paint.Align.CENTER
                typeface = Typeface.create(if (bold) "serif" else "sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            canvas.drawText(text.take(130), width / 2f, y, paint)
        }
        centered(issuer.ifBlank { "ORGANIZACJA" }.uppercase(), 82f, 18f, navy, true)
        centered("CERTYFIKAT", 155f, 34f, navy, true)
        centered("potwierdzenie udziału / ukończenia szkolenia", 184f, 14f, muted)
        centered("niniejszym potwierdza się, że", 232f, 15f, ink)
        centered(recipient, 278f, 28f, navy, true)
        canvas.drawLine(180f, 290f, width - 180f, 290f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; strokeWidth = 1.2f })
        centered("ukończył(a) szkolenie:", 323f, 15f, ink)
        centered(course, 358f, 22f, navy, true)
        if (scope.isNotBlank()) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 11f; textAlign = Paint.Align.CENTER }
            var rest = scope.replace('\n', ' ')
            val lines = mutableListOf<String>()
            repeat(3) {
                if (rest.isNotBlank()) {
                    val count = paint.breakText(rest, true, (width - 150f), null).coerceAtLeast(1)
                    lines += rest.substring(0, count).trim()
                    rest = rest.substring(count).trim()
                }
            }
            lines.forEachIndexed { index, line -> canvas.drawText(line, width / 2f, 382f + index * 14f, paint) }
        }
        val meta = listOfNotNull(hours.takeIf { it.isNotBlank() }?.let { "Liczba godzin: $it" },
            "Data wydania: $issueDate", number.takeIf { it.isNotBlank() }?.let { "Nr: $it" }).joinToString("   •   ")
        centered(meta, 430f, 10f, muted)
        centered("Odniesienie: ${profile.reference}", 452f, 9f, muted)
        centered(profile.limitation, 468f, 7.5f, muted)
        val signaturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 10f }
        canvas.drawLine(90f, 515f, 310f, 515f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; strokeWidth = 0.8f })
        canvas.drawText("Podpis osoby upoważnionej", 90f, 532f, signaturePaint)
        canvas.drawText(signatory.take(70), 90f, 548f, signaturePaint)
        canvas.drawText("Dokument do zatwierdzenia przez wystawcę", width - 350f, 565f, signaturePaint)
        signatureId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) }
            ?.let { drawCertificateImage(canvas, it, Rect(115, 465, 285, 510)) }
        stampId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) }
            ?.let { drawCertificateImage(canvas, it, Rect(width - 245, 435, width - 95, 555)) }
        pdf.finishPage(page)
        ByteArrayOutputStream().use { output ->
            pdf.writeTo(output)
            output.toByteArray()
        }
    } finally { pdf.close() }
}

private fun renderCertificatePdfPreview(context: Context, pdfBytes: ByteArray): Bitmap {
    val previewFile = File.createTempFile("certificate-preview-", ".pdf", context.cacheDir)
    return try {
        previewFile.writeBytes(pdfBytes)
        ParcelFileDescriptor.open(previewFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                renderer.openPage(0).use { page ->
                    Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888).also { bitmap ->
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    } finally {
        previewFile.delete()
    }
}

private fun drawCertificateImage(canvas: android.graphics.Canvas, bitmap: Bitmap, target: Rect) {
    val scale = minOf(target.width().toFloat() / bitmap.width.coerceAtLeast(1),
        target.height().toFloat() / bitmap.height.coerceAtLeast(1))
    val width = (bitmap.width * scale).toInt()
    val height = (bitmap.height * scale).toInt()
    val dest = Rect(target.centerX() - width / 2, target.centerY() - height / 2,
        target.centerX() + width / 2, target.centerY() + height / 2)
    canvas.drawBitmap(bitmap, null, dest, Paint(Paint.ANTI_ALIAS_FLAG))
}
