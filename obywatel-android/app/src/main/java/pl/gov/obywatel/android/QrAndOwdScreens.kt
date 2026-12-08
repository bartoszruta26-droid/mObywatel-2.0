// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import pl.gov.obywatel.android.network.tor.TorClientSettingsScreen
import pl.gov.obywatel.android.network.tor.StudiaOnlineBulkDownloadScreen

import android.os.Bundle
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import java.util.UUID
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import kotlin.math.roundToInt
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Image as ImageIcon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.gov.obywatel.android.ui.theme.ObywatelTheme
import pl.gov.obywatel.android.ui.identity.IdentityDocumentsScreen
import pl.gov.obywatel.android.ui.documents.DocumentsScreen
import pl.gov.obywatel.android.ui.services.PublicServicesScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Ekrany i narzędzia kodów QR oraz dokumentów OWD.
// Wydzielone z MainActivity.kt; elementy pomocnicze pozostają prywatne dla tego pliku.

private fun documentIconFor(documentId: String): ImageVector = when (documentId) {
    "identity" -> Icons.Filled.CreditCard
    "passport" -> Icons.Filled.Public
    "registry", "parliament", "church", "business", "bank_accounts" -> Icons.Filled.AccountBalance
    "family" -> Icons.Filled.Fingerprint
    "training", "student" -> Icons.Filled.Badge
    "disability", "vaccines" -> Icons.Filled.HealthAndSafety
    "civil", "signed_pdf" -> Icons.Filled.Description
    "loyalty_cards" -> Icons.Filled.CreditCard
    "branding" -> Icons.Filled.Info
    else -> Icons.Filled.Description
}

private fun categoryIconFor(category: String): Int? = when (category) {
    "Zdrowie" -> R.drawable.mob_health
    "Rodzina" -> R.drawable.family
    "Edukacja" -> R.drawable.education
    "Praca" -> R.drawable.work
    "Finanse i podatki" -> R.drawable.mob_payments
    "Transport", "Kierowca i pojazdy", "Podróże" -> R.drawable.mob_transport
    "Nieruchomości" -> R.drawable.real_estate
    "Środowisko" -> R.drawable.mob_environment
    "Bezpieczeństwo" -> R.drawable.mob_cyber_safety
    "Prawo i obywatel", "Sprawy urzędowe" -> R.drawable.law_citizenship
    "Kultura i dziedzictwo" -> R.drawable.culture_heritage
    "Sport" -> R.drawable.sport
    "Organizacje społeczne" -> R.drawable.social_organizations
    "Kościół i wspólnoty" -> R.drawable.church_communities
    else -> null
}


@Composable
internal fun QrToolsScreen() {
    var activeGenerator by remember { mutableStateOf("owd") }
    BackHandler(enabled = activeGenerator != "owd") { activeGenerator = "owd" }
    when (activeGenerator) {
        "vcard" -> Column(Modifier.fillMaxSize()) { QrSubscreenHeader("Wróć do generatorów") { activeGenerator = "owd" }; Box(Modifier.weight(1f)) { VCardQrScreen() } }
        "contact_business_card" -> Box(Modifier.fillMaxSize()) {
            ContactBusinessCardScreen(onBack = { activeGenerator = "owd" })
        }
        "file_transfer" -> Column(Modifier.fillMaxSize()) { QrSubscreenHeader("Wróć do generatorów") { activeGenerator = "owd" }; Box(Modifier.weight(1f)) { QrFileTransferScreen() } }
        "url" -> Column(Modifier.fillMaxSize()) { QrSubscreenHeader("Wróć do generatorów") { activeGenerator = "owd" }; Box(Modifier.weight(1f)) { WebsiteQrScreen() } }
        else -> OwdHubScreen(
            onOpenVCard = { activeGenerator = "vcard" },
            onOpenWebsite = { activeGenerator = "url" },
            onOpenContactBusinessCard = { activeGenerator = "contact_business_card" },
            onOpenFileTransfer = { activeGenerator = "file_transfer" }
        )
    }
}

@Composable
private fun QrSubscreenHeader(label: String, onBack: () -> Unit) {
    Text("‹  $label", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onBack).padding(horizontal = 20.dp, vertical = 8.dp))
}

@Composable
private fun QrBrandingControls(
    branding: String, onBrandingChange: (String) -> Unit, logoLoaded: Boolean,
    onChooseLogo: () -> Unit, onClearLogo: () -> Unit,
    assetId: String, onAssetChange: (String) -> Unit,
    logoPercent: Int, onLogoPercentChange: (Int) -> Unit
) {
    val context = LocalContext.current
    var showAssets by remember { mutableStateOf(false) }
    val assets = remember { DocumentBrandStore.list(context).filter { asset ->
        asset.mimeType.startsWith("image/") || asset.kind in setOf(
            "Herb", "Godło", "Logo", "Flaga", "Symbol", "Ikona", "Ikona wektorowa",
            "Ikona wektorowa kafelka", "Fotografia", "Tło dokumentu", "Tło kafelka",
            "Tło wektorowe", "Tło graficzne", "Znak wodny", "Animowany hologram",
            "Grafika wektorowa tła kafelków"
        )
    }.distinctBy { it.id }.sortedBy { it.label } }
    Text("Znak graficzny w kodzie QR", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    listOf(QR_BRAND_STATE to "Godło / zasób graficzny aplikacji", QR_BRAND_FILE to "Logo z pliku", QR_BRAND_NONE to "Bez znaku").forEach { (value, label) ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onBrandingChange(value) }) {
            RadioButton(selected = branding == value, onClick = { onBrandingChange(value) })
            Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (branding == QR_BRAND_STATE) {
        OutlinedButton(onClick = { showAssets = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Wybierz grafikę: " + (assets.firstOrNull { it.id == assetId }?.label ?: "Godło domyślne"))
        }
        if (showAssets) {
            var query by remember { mutableStateOf("") }
            val matches = remember(assets, query) {
                assets.filter { query.isBlank() || listOf(it.label, it.owner, it.kind).any { value -> value.contains(query, ignoreCase = true) } }
            }
            AlertDialog(
                onDismissRequest = { showAssets = false },
                title = { Text("Wybierz zasób graficzny") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(query, { query = it }, label = { Text("Szukaj grafiki") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        LazyColumn(Modifier.fillMaxWidth().height(320.dp)) {
                            item {
                                TextButton(onClick = { onAssetChange(""); showAssets = false }) { Text("Godło domyślne") }
                            }
                            items(matches, key = { it.id }) { asset ->
                                val preview = remember(asset.id) { DocumentBrandStore.preview(context, asset.id, asset) }
                                Row(Modifier.fillMaxWidth().clickable(enabled = preview != null) {
                                    onAssetChange(asset.id); showAssets = false
                                }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (preview != null) Image(preview.asImageBitmap(), contentDescription = null,
                                        modifier = Modifier.size(42.dp), contentScale = ContentScale.Fit)
                                    Column(Modifier.weight(1f)) {
                                        Text(asset.label, fontWeight = FontWeight.Medium)
                                        Text(asset.kind, style = MaterialTheme.typography.bodySmall)
                                        if (preview == null) Text("Brak dostępnej miniatury", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (asset.id == assetId) Text("Wybrano", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showAssets = false }) { Text("Zamknij") } }
            )
        }
    }
    if (branding == QR_BRAND_FILE) {
        OutlinedButton(onClick = onChooseLogo, modifier = Modifier.fillMaxWidth()) { Text(if (logoLoaded) "Zmień załączone logo" else "Wybierz logo z pliku") }
        if (logoLoaded) OutlinedButton(onClick = onClearLogo, modifier = Modifier.fillMaxWidth()) { Text("Usuń załączone logo") }
    }
    if (branding != QR_BRAND_NONE) {
        Text("Rozmiar grafiki: $logoPercent% szerokości kodu QR", fontWeight = FontWeight.SemiBold)
        Slider(value = logoPercent.toFloat(), onValueChange = { onLogoPercentChange(qrLogoPercent(it.roundToInt())) },
            valueRange = QR_LOGO_MIN_PERCENT.toFloat()..QR_LOGO_MAX_PERCENT.toFloat(),
            steps = QR_LOGO_MAX_PERCENT - QR_LOGO_MIN_PERCENT - 1, modifier = Modifier.fillMaxWidth())
        Text("Jeśli kod nie przejdzie kontroli odczytu, zmniejsz znak. Sprawdź również skanowanie aparatem.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun DocumentDetailsScreen(
    documentId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val normalizedId = when (documentId) {
        "0" -> "profile"
        "1" -> "identity"
        "2" -> "passport"
        "3" -> "family"
        "4" -> "parliament"
        "5" -> "training"
        "6" -> "student"
        "7" -> "disability"
        "8", "loyalty_cards" -> "loyalty"
        "identity_card" -> "identity"
        else -> documentId
    }
    val allValues = remember { DemoIdentityStore.load(context) }
    val title = documentDisplayOptions.firstOrNull { it.first == normalizedId }?.second
        ?: when (normalizedId) {
            "loyalty" -> "Karty lojalnościowe"
            else -> normalizedId.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
    val settings = rememberLegitimacyPreviewSettings(normalizedId).value
    val previewValues = remember(allValues, normalizedId) {
        allValues.toMutableMap().apply {
            if (normalizedId == "disability" && this["firstNames"].isNullOrBlank()) {
                this["firstNames"] = this["disabilityPersonName"].orEmpty()
            }
        }
    }
    val options = credentialFieldOptions(normalizedId)
    val previewFields = options.map { (key, label) ->
        Triple(key, label, previewValues[key].orEmpty().ifBlank { "—" })
    }
    val (frontPreviewFields, reversePreviewFields) =
        splitCredentialFieldsForSides(
            previewFields, settings.orientation, settings.visibleFieldsConfigured, settings.visibleFields, settings.fieldSides
        )
    val holder = when {
        previewValues["studentNames"].orEmpty().isNotBlank() -> previewValues["studentNames"].orEmpty()
        previewValues["passportHolderNames"].orEmpty().isNotBlank() -> previewValues["passportHolderNames"].orEmpty()
        previewValues["disabilityPersonName"].orEmpty().isNotBlank() -> previewValues["disabilityPersonName"].orEmpty()
        else -> listOf(previewValues["firstNames"].orEmpty(), previewValues["lastName"].orEmpty())
            .filter { it.isNotBlank() }.joinToString(" ").ifBlank { "DANE POSIADACZA" }
    }
    val photoBitmap = remember(previewValues["photo"]) {
        runCatching {
            val encoded = previewValues["photo"].orEmpty()
            if (encoded.isBlank()) null else {
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrNull()
    }
    val validity = credentialValidityForDocument(normalizedId, previewValues)
    val hasData = options.any { (key, _) -> !previewValues[key].isNullOrBlank() } ||
        (normalizedId == "disability" && !previewValues["disabilityPersonName"].isNullOrBlank())
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "‹  Wróć do dokumentów",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 6.dp)
        )
        Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Podgląd dokumentu", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (settings.showCard) {
            UnifiedCredentialCard(
                documentKey = normalizedId,
                title = title.uppercase(),
                subtitle = "Podgląd danych zapisanych w aplikacji",
                holderName = holder,
                fields = frontPreviewFields,
                settings = settings,
                photo = photoBitmap,
                validity = validity
            )
            if (settings.showReverse && reversePreviewFields.isNotEmpty()) {
                UnifiedCredentialCard(
                    documentKey = "${normalizedId}_reverse",
                    title = "${title.uppercase()} — REWERS",
                    subtitle = "Dalsze dane dokumentu",
                    holderName = holder,
                    fields = reversePreviewFields,
                    settings = settings.copy(showPhoto = false, showFlag = false, showCrest = false, showLogo = false, showHologram = false),
                    validity = validity
                )
            }
        } else {
            Text("Podgląd karty jest wyłączony w ustawieniach wyglądu tego dokumentu.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        if (!hasData) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text("Brak zapisanych danych. Ten ekran prezentuje wyłącznie podgląd; edycja znajduje się w ustawieniach konkretnego dokumentu.",
                    Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/**
 * Shared vCard-inspired action tile for every entry in the QR hub.
 * Explicit actions create an offer or launch a scanner; rendering alone never shares data.
 */
@Composable
private fun QrActionTile(title: String, subtitle: String, icon: ImageVector, tag: String, onClick: () -> Unit) {
    MoreTileSurface(Modifier.clickable(onClick = onClick).testTag(tag)) {
        MoreTileHeading(title, subtitle, leading = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        }, trailing = {
            Text("Otwórz  ›", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        })
    }
}

@Composable
private fun OwdHubScreen(onOpenVCard: () -> Unit, onOpenWebsite: () -> Unit, onOpenContactBusinessCard: () -> Unit, onOpenFileTransfer: () -> Unit) {
    val context = LocalContext.current
    var offerQr by remember { mutableStateOf<Bitmap?>(null) }
    var offerQrRemainingSeconds by remember { mutableIntStateOf(0) }
    var sessionMessage by remember { mutableStateOf("") }
    LaunchedEffect(offerQr) {
        if (offerQr == null) {
            offerQrRemainingSeconds = 0
        } else {
            offerQrRemainingSeconds = 180
            while (offerQrRemainingSeconds > 0) {
                delay(1_000)
                offerQrRemainingSeconds = (offerQrRemainingSeconds - 1).coerceAtLeast(0)
            }
            offerQr = null
            sessionMessage = "Oferta QR OWD wygasła. Utwórz nowy kod."
        }
    }
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val scanned = result.contents
        if (scanned != null) {
            sessionMessage = runCatching {
                val offer = OwdSecurity.validateOffer(scanned)
                "Rozpoznano ofertę OWD. Sesja: ${offer.getString("sessionId").take(12)}… Dane nie zostały przesłane."
            }.getOrElse { "Nieprawidłowa lub wygasła oferta OWD: ${it.message ?: "błąd walidacji"}" }
        } else sessionMessage = "Skanowanie anulowano."
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Kod QR", color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Generatory kodów i Obywatelska Wymiana Danych", color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        QrActionTile("Wizytówka kontaktowa vCard 4.0", "Dane osoby lub organizacji, zapis VCF i kod QR.",
            Icons.Filled.Badge, "qr-contact-card", onOpenContactBusinessCard)
        QrActionTile("Utwórz kod QR sesji OWD", "Jedno dotknięcie — oferta sesji ważna 180 sekund, bez danych osobowych.",
            Icons.Filled.QrCode2, "qr-create-offer") {
            offerQr = null
            runCatching {
                // An offer contains only protocol metadata, nonce and public key.
                // No profile store is accessed and no transfer is performed here.
                val (offer, _) = OwdSecurity.createOffer()
                generateBrandedQr(context, offer.encodedQrPayload, QR_BRAND_NONE, null)
            }.onSuccess {
                offerQrRemainingSeconds = 180
                offerQr = it
                sessionMessage = "Utworzono ofertę sesji OWD."
            }.onFailure { sessionMessage = it.message ?: "Nie udało się utworzyć sesji." }
        }
        offerQr?.let { bitmap ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Oferta OWD • ${offerQrRemainingSeconds / 60}:${(offerQrRemainingSeconds % 60).toString().padStart(2, '0')}",
                        fontWeight = FontWeight.Bold)
                    Image(bitmap.asImageBitmap(), contentDescription = "Kod QR oferty sesji OWD",
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).testTag("qr-offer-image"), contentScale = ContentScale.Fit)
                    Text("Kod nie zawiera danych osobowych. Obecna wersja rozpoznaje ofertę, ale nie realizuje jeszcze transferu rekordów.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { offerQr = null; sessionMessage = "Zamknięto ofertę OWD." },
                        modifier = Modifier.fillMaxWidth()) { Text("Zamknij kod") }
                }
            }
        }
        QrActionTile("Skanuj kod QR OWD", "Rozpoznaj i zweryfikuj ofertę drugiego urządzenia.",
            Icons.Filled.QrCode2, "qr-scan-offer") {
            scanLauncher.launch(ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setPrompt("Zeskanuj kod sesji OWD drugiego urządzenia")
                setBeepEnabled(false)
                setOrientationLocked(false)
            })
        }
        QrActionTile("Transfer plików przez QR", "Wyślij lub odbierz mały plik przez jeden kod albo animowaną sekwencję.",
            Icons.Filled.QrCode2, "qr-file-transfer", onOpenFileTransfer)
        QrActionTile("Generator QR z pliku vCard", "Wczytaj istniejący plik VCF lub użyj danych kontaktowych.",
            Icons.Filled.Badge, "qr-vcard-generator", onOpenVCard)
        QrActionTile("Kod QR strony internetowej", "Wprowadź adres URL i zapisz grafikę QR.",
            Icons.Filled.Public, "qr-website-generator", onOpenWebsite)
        if (sessionMessage.isNotBlank()) Text(sessionMessage, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        Text("Oferty OWD nie zawierają danych osobowych. Właściwy transfer wymaga osobnego bezpiecznego połączenia i autoryzacji odbiorcy.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SaveQrImageButton(bitmap: Bitmap, fileName: String) {
    val context = LocalContext.current
    var pendingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var saveMessage by remember { mutableStateOf("") }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri: Uri? ->
        val image = pendingBitmap
        pendingBitmap = null
        if (uri == null) {
            saveMessage = "Zapis obrazu anulowano."
        } else if (image == null) {
            saveMessage = "Brak obrazu do zapisania. Wygeneruj kod ponownie."
        } else {
            val diagnosticStartedAt = android.os.SystemClock.elapsedRealtime()
            runCatching {
                val output = context.contentResolver.openOutputStream(uri, "wt")
                    ?: error("Android nie udostępnił strumienia zapisu.")
                output.use { stream ->
                    check(image.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "Nie udało się zakodować obrazu PNG." }
                    stream.flush()
                }
                val saved = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: error("Nie można ponownie odczytać zapisanego obrazu.")
                require(saved.width == image.width && saved.height == image.height) {
                    "Weryfikacja zapisu PNG nie powiodła się."
                }
                ActivityHistoryStore.record(context, "Import i eksport", "Wyeksportowano grafikę kodu QR",
                    details = "PNG: ${saved.width} × ${saved.height} px")
                ActivityDiagnostics.record(context, "qr.export", "Eksport grafiki QR", "Powodzenie",
                    android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt)
                "Zapisano grafikę QR jako PNG (${saved.width} × ${saved.height} px)."
            }.onSuccess { saveMessage = it }
                .onFailure {
                    ActivityHistoryStore.record(context, "Import i eksport", "Eksport grafiki kodu QR",
                        outcome = "Błąd")
                    ActivityDiagnostics.record(context, "qr.export", "Eksport grafiki QR", "Błąd",
                        android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, it)
                    saveMessage = "Błąd zapisu grafiki: ${it.message ?: "nieznany błąd"}"
                }
        }
    }
    OutlinedButton(
        onClick = {
            pendingBitmap = bitmap
            saveLauncher.launch(fileName)
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Zapisz grafikę QR (PNG)") }
    if (saveMessage.isNotBlank()) {
        Text(saveMessage, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WebsiteQrScreen() {
    val context = LocalContext.current
    var address by remember { mutableStateOf("https://") }
    var branding by remember { mutableStateOf(QR_BRAND_NONE) }
    var uploadedLogo by remember { mutableStateOf<Bitmap?>(null) }
    var assetId by rememberSaveable { mutableStateOf("") }
    var logoPercent by rememberSaveable { mutableIntStateOf(QR_LOGO_DEFAULT_PERCENT) }
    val libraryLogo = remember(assetId) {
        assetId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) }
    }
    var message by remember { mutableStateOf("Wpisz pełny adres strony internetowej.") }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching { loadQrLogo(context, uri) }
            .onSuccess { uploadedLogo = it; message = "Wczytano logo z pliku." }
            .onFailure { message = "Błąd wczytywania logo: " + (it.message ?: "nieprawidłowy obraz") }
    }
    val normalized = address.trim()
    val validUrl = runCatching { val parsed = Uri.parse(normalized); (parsed.scheme == "https" || parsed.scheme == "http") && !parsed.host.isNullOrBlank() }.getOrDefault(false)
    val qrResult = remember(normalized, branding, uploadedLogo, assetId, libraryLogo, logoPercent) {
        if (!validUrl || (branding == QR_BRAND_FILE && uploadedLogo == null)) null
        else runCatching {
            require(branding != QR_BRAND_STATE || assetId.isBlank() || libraryLogo != null) { "Wybrana grafika jest niedostępna." }
            generateBrandedQr(context, normalized, branding, uploadedLogo, libraryLogo, logoPercent)
        }
    }
    val qrBitmap = qrResult?.getOrNull()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Kod QR strony internetowej", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Kod zawiera adres strony. Zeskanowanie otworzy go w przeglądarce po zatwierdzeniu przez użytkownika.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(value = address, onValueChange = { address = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Adres strony (URL)") }, placeholder = { Text("https://example.org") }, singleLine = true)
        QrBrandingControls(branding, { branding = it }, uploadedLogo != null, { logoPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/*")) }, { uploadedLogo = null; message = "Usunięto logo." },
            assetId, { assetId = it }, logoPercent, { logoPercent = it })
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (qrBitmap != null) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kod QR strony", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Image(qrBitmap.asImageBitmap(), contentDescription = "Kod QR strony internetowej", modifier = Modifier.size(260.dp), contentScale = ContentScale.Fit)
                     Text(normalized, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    SaveQrImageButton(qrBitmap, "adres-url-qr.png")
                }
            }
        } else Text(if (!validUrl) "Podaj poprawny adres rozpoczynający się od http:// lub https://." else qrResult?.exceptionOrNull()?.message ?: "Wybierz logo z pliku albo ustaw opcję „Bez znaku”.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text("Grafika znajduje się w środku kodu QR. Przed publikacją sprawdź skanowanie na kilku urządzeniach.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
@Composable
private fun VCardQrScreen() {
    val context = LocalContext.current
    val contactFields = remember {
        val profile = DemoIdentityStore.load(context)
        val firstNames = profile["firstNames"].orEmpty().trim()
        val lastName = profile["lastName"].orEmpty().trim()
        val displayName = listOf(firstNames, lastName).filter { it.isNotBlank() }.joinToString(" ")
        mutableStateMapOf(
            "FN" to displayName,
            "N" to listOf(lastName, firstNames, "", "", "").joinToString(";"),
            "ORG" to profile["contactOrganization"].orEmpty(),
            "TITLE" to profile["contactTitle"].orEmpty(),
            "TEL" to profile["contactPhone"].orEmpty(),
            "EMAIL" to profile["contactEmail"].orEmpty(),
            "URL" to profile["contactUrl"].orEmpty(),
            "ADR" to profile["contactAddress"].orEmpty()
        )
    }
    var importMessage by remember {
        val hasProfileName = contactFields["FN"].orEmpty().isNotBlank()
        mutableStateOf(
            if (hasProfileName) "Wstępnie uzupełniono dane profilu. Sprawdź i popraw pola przed utworzeniem kodu."
            else "Brak imienia i nazwiska w profilu. Uzupełnij dane ręcznie lub wczytaj plik .vcf."
        )
    }
    var branding by remember { mutableStateOf(QR_BRAND_NONE) }
    var uploadedLogo by remember { mutableStateOf<Bitmap?>(null) }
    var assetId by rememberSaveable { mutableStateOf("") }
    var logoPercent by rememberSaveable { mutableIntStateOf(QR_LOGO_DEFAULT_PERCENT) }
    val libraryLogo = remember(assetId) {
        assetId.takeIf { it.isNotBlank() }?.let { DocumentBrandStore.preview(context, it) }
    }
    var logoMessage by remember { mutableStateOf("Nie wybrano pliku logo.") }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching { loadQrLogo(context, uri) }
            .onSuccess { uploadedLogo = it; logoMessage = "Wczytano logo z pliku." }
            .onFailure { logoMessage = "Błąd wczytywania logo: " + (it.message ?: "nieprawidłowy obraz") }
    }
    val vCardPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Nie udało się odczytać pliku.")
            val parsed = parseVCardContact(raw)
            parsed.forEach { (key, value) -> contactFields[key] = value }
            require(contactFields["FN"].orEmpty().isNotBlank() || contactFields["N"].orEmpty().isNotBlank()) {
                "Plik nie zawiera nazwy kontaktu (FN/N)."
            }
            importMessage = "Zaimportowano dane. Sprawdź ich zakres przed udostępnieniem."
        }.onFailure { importMessage = "Błąd importu: " + (it.message ?: "nieprawidłowy plik vCard") }
    }
    val contactSnapshot = contactFields.toMap()
    val displayName = contactSnapshot["FN"].orEmpty().trim()
    // encodeContact requires FN; do not invoke it while the form is still empty.
    // A validation error must never escape composition and terminate the activity.
    val payload = remember(contactSnapshot) {
        if (displayName.isBlank()) ""
        else runCatching { buildVCardPayload(contactSnapshot) }.getOrDefault("")
    }
    val qrResult = remember(payload, branding, uploadedLogo, assetId, libraryLogo, logoPercent) {
        if (payload.isBlank() || (branding == QR_BRAND_FILE && uploadedLogo == null)) null
        else runCatching {
            require(branding != QR_BRAND_STATE || assetId.isBlank() || libraryLogo != null) { "Wybrana grafika jest niedostępna." }
            generateBrandedQr(context, payload, branding, uploadedLogo, libraryLogo, logoPercent)
        }
    }
    val qrBitmap = qrResult?.getOrNull()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Kod QR", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Generator kodu kontaktowego", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Utwórz kod QR zawierający wizytówkę vCard. Zgodna aplikacja odbiorcy może odczytać dane i zaproponować zapis kontaktu.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF2EC))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Wizytówka kontaktowa", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                Text("Kod zawiera dane kontaktowe wybrane przez użytkownika.", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
            }
        }
        OutlinedButton(onClick = { vCardPicker.launch(arrayOf("text/vcard", "text/x-vcard", "text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text("Wczytaj plik vCard (.vcf)")
        }
        Text(importMessage, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        QrBrandingControls(
            branding = branding,
            onBrandingChange = { branding = it },
            logoLoaded = uploadedLogo != null,
            onChooseLogo = { logoPicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/*")) },
            onClearLogo = { uploadedLogo = null; logoMessage = "Usunięto logo." },
            assetId = assetId, onAssetChange = { assetId = it },
            logoPercent = logoPercent, onLogoPercentChange = { logoPercent = it }
        )
        Text(logoMessage, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text("Dane kontaktowe", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text("Pola są domyślnie uzupełniane z profilu. Możesz je edytować przed wygenerowaniem wizytówki. Dane identyfikacyjne, takie jak PESEL i numery dokumentów, nie są kopiowane do kodu QR.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        val fields = listOf(
            "FN" to "Nazwa wyświetlana",
            "N" to "Nazwisko;Imię;Drugie imię;Prefiks;Sufiks",
            "ORG" to "Organizacja",
            "TITLE" to "Stanowisko",
            "TEL" to "Telefon",
            "EMAIL" to "Adres e-mail",
            "URL" to "Strona internetowa",
            "ADR" to "Ulica;Miasto;Region;Kod;Kraj"
        )
        fields.forEach { (key, label) ->
            OutlinedTextField(
                value = contactFields[key].orEmpty(),
                onValueChange = { contactFields[key] = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label) },
                singleLine = key != "N" && key != "ADR"
            )
        }
        OutlinedButton(onClick = {
            contactFields.keys.toList().forEach { contactFields[it] = "" }
            importMessage = "Wyczyszczono formularz."
        }, modifier = Modifier.fillMaxWidth()) { Text("Wyczyść dane") }
        if (qrBitmap != null) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Twój kod QR", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Image(qrBitmap.asImageBitmap(), contentDescription = "Kod QR z wizytówką vCard", modifier = Modifier.size(250.dp), contentScale = ContentScale.Fit)
                    SaveQrImageButton(qrBitmap, "wizytowka-vcard-qr.png")
                  }
            }
        } else {
            val hint = when {
                displayName.isBlank() -> "Wpisz nazwę wyświetlaną (FN), aby wygenerować wizytówkę."
                branding == QR_BRAND_FILE && uploadedLogo == null -> "Wybierz logo z pliku albo ustaw opcję „Bez znaku”."
                else -> qrResult?.exceptionOrNull()?.message ?: "Nie udało się przygotować kodu QR. Sprawdź dane kontaktowe i spróbuj ponownie."
            }
            Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Text("Prywatność: kod ujawnia każdej osobie skanującej wszystkie zapisane w nim dane. Nie dodawaj numeru PESEL, danych dokumentu ani informacji poufnych.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

private fun parseVCardContact(raw: String): Map<String, String> {
    val unfolded = raw.replace("\r\n ", "").replace("\n ", "").replace("\r ", "")
    val result = mutableMapOf<String, String>()
    unfolded.lineSequence().forEach { line ->
        val colon = line.indexOf(':')
        if (colon <= 0) return@forEach
        val property = line.substring(0, colon).substringBefore(';').substringBefore('.').uppercase()
        val value = line.substring(colon + 1)
            .replace("\\n", "\n").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\")
        if (property in setOf("FN", "N", "ORG", "TITLE", "TEL", "EMAIL", "URL", "ADR") && value.isNotBlank()) {
            result[property] = if (result[property].isNullOrBlank()) value else result[property] + "; " + value
        }
    }
    return result
}

private fun buildVCardPayload(fields: Map<String, String>): String =
    VCardCodec.encodeContact(fields)

