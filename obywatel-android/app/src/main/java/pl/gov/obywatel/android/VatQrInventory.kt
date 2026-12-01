// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import java.util.UUID
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp

/** QR inventory for humanitarian/export consignments. QR codes identify records; they do not prove customs exit. */
internal enum class VatQrActorRole { BUYER, CARRIER, RECIPIENT, BISHOP, APOSTLE, CHURCH_REPRESENTATIVE, PRESIDENT, DEPUTY, WITNESS, ORGANIZATION }

internal data class VatQrConfirmation(
    val actorId: String,
    val actorName: String,
    val actorRole: VatQrActorRole,
    val destination: String,
    val confirmedAtEpochMillis: Long,
    val evidenceReference: String = "",
    val statement: String = "",
    val evidenceSha256: String = "",
    val evidenceFileSizeBytes: Long = 0L,
    val evidenceLastModifiedEpochMillis: Long = 0L,
    val evidenceMimeType: String = ""
)

internal data class VatQrItem(
    val itemId: String = UUID.randomUUID().toString(),
    val consignmentId: String,
    val invoiceNumber: String,
    val description: String,
    val quantity: String,
    val serialOrBatch: String = "",
    val declaredDestination: String,
    val finalRecipient: String,
    val qrToken: String = UUID.randomUUID().toString(),
    val confirmations: List<VatQrConfirmation> = emptyList(),
    val mrn: String = "",
    val massNetKg: String = "",
    val massGrossKg: String = "",
    val cnHsCode: String = "",
    val dispatchPlace: String = "",
    val dispatchDate: String = "",
    val exitDate: String = "",
    val deliveryDate: String = "",
    val evidenceIssuer: String = "",
    val issuerAuthority: String = "",
    val sourceDocumentReference: String = "",
    val sourceDocumentSha256: String = "",
    val sourceDocumentSizeBytes: Long = 0L,
    val sourceDocumentMimeType: String = "",
    val sourceDocumentAddedAtEpochMillis: Long = 0L,
    val sourceVerificationStatus: String = "niezweryfikowany",
    val evidenceClassification: String = "pomocniczy"
)

internal data class VatQrScanResult(val item: VatQrItem, val confirmation: VatQrConfirmation)

/**
 * The encrypted local register stores item-level identities and append-only receipt events.
 * A QR payload is an opaque record token, not a customs MRN or a statement that export occurred.
 */
internal object VatQrInventory {
    private const val FILE_NAME = "vat_qr_inventory.enc"
    private const val KEY_ALIAS = "obywatel_vat_qr_aes"

    fun load(context: Context): List<VatQrItem> {
        val file = File(context.noBackupFilesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return decode(JSONArray(decrypt(file.readBytes()).toString(Charsets.UTF_8)))
    }

    fun save(context: Context, items: List<VatQrItem>) {
        require(items.map { it.itemId }.distinct().size == items.size) { "Powtórzony identyfikator przedmiotu." }
        require(items.map { it.qrToken }.distinct().size == items.size) { "Powtórzony token QR." }
        val target = File(context.noBackupFilesDir, FILE_NAME)
        val temporary = File(context.noBackupFilesDir, "$FILE_NAME.tmp")
        temporary.writeBytes(encrypt(encode(items).toString().toByteArray(Charsets.UTF_8)))
        try {
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun add(context: Context, item: VatQrItem) {
        require(item.consignmentId.isNotBlank() && item.description.isNotBlank()) { "Wymagany jest numer przesyłki i opis towaru." }
        val current = load(context)
        require(current.none { it.itemId == item.itemId || it.qrToken == item.qrToken }) { "Przedmiot lub kod QR już istnieje." }
        save(context, current + item)
    }

    fun qrPayload(item: VatQrItem): String = "OBYWATEL-VATQR:1:${item.itemId}:${item.qrToken}"

    fun createQrBitmap(item: VatQrItem, size: Int = 768): Bitmap {
        require(size in 128..2048)
        val matrix = QRCodeWriter().encode(qrPayload(item), BarcodeFormat.QR_CODE, size, size,
            mapOf(EncodeHintType.MARGIN to 2))
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            for (x in 0 until size) for (y in 0 until size) bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        }
    }

    /** Records a scan only after exact token match; caller must separately authenticate the actor. */
    fun confirmScan(
        context: Context,
        rawQr: String,
        actorId: String,
        actorName: String,
        role: VatQrActorRole,
        destination: String,
        evidenceReference: String = "",
        statement: String = ""
    ): VatQrScanResult {
        require(actorId.isNotBlank() && actorName.isNotBlank() && destination.isNotBlank())
        val (itemId, token) = parseQrPayload(rawQr)
        val all = load(context).toMutableList()
        val index = all.indexOfFirst { it.itemId == itemId && it.qrToken == token }
        require(index >= 0) { "Kod QR nie występuje w lokalnej ewidencji." }
        val item = all[index]
        val evidenceFile = evidenceReference.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isFile }
        val event = VatQrConfirmation(
            actorId, actorName, role, destination, System.currentTimeMillis(), evidenceReference, statement,
            evidenceFile?.let { sha256(it) } ?: "",
            evidenceFile?.length() ?: 0L,
            evidenceFile?.lastModified() ?: 0L,
            evidenceFile?.let { android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.extension.lowercase()) } ?: ""
        )
        val delivered = role == VatQrActorRole.RECIPIENT || role == VatQrActorRole.ORGANIZATION
        val deliveryDate = if (delivered) android.text.format.DateFormat.format("yyyy-MM-dd", java.util.Date(event.confirmedAtEpochMillis)).toString() else item.deliveryDate
        val updated = item.copy(confirmations = item.confirmations + event, deliveryDate = deliveryDate)
        all[index] = updated
        save(context, all)
        return VatQrScanResult(updated, event)
    }

    fun exportQrPng(context: Context, item: VatQrItem): File {
        val file = File(context.cacheDir, "vat-qr-${item.itemId}.png")
        file.outputStream().use { output ->
            check(createQrBitmap(item).compress(Bitmap.CompressFormat.PNG, 100, output)) { "Nie udało się zapisać kodu QR." }
        }
        return file
    }

    fun exportQrPdf(context: Context, items: List<VatQrItem>): File {
        require(items.isNotEmpty()) { "Brak pozycji do wydrukowania." }
        val file = File(context.cacheDir, "vat-qr-labels.pdf")
        val document = PdfDocument()
        try {
            items.forEachIndexed { index, item ->
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, index + 1).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas
                val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; color = Color.BLACK; isFakeBoldText = true }
                val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; color = Color.BLACK }
                canvas.drawText("Etykieta identyfikacyjna przedmiotu", 40f, 60f, title)
                canvas.drawBitmap(createQrBitmap(item, 512), null, RectF(100f, 100f, 495f, 495f), null)
                canvas.drawText("Przedmiot: ${item.description.take(65)}", 40f, 540f, body)
                canvas.drawText("Przesyłka: ${item.consignmentId}", 40f, 570f, body)
                canvas.drawText("Faktura: ${item.invoiceNumber}", 40f, 600f, body)
                canvas.drawText("Ilość: ${item.quantity}", 40f, 630f, body)
                canvas.drawText("Odbiorca: ${item.finalRecipient.take(65)}", 40f, 660f, body)
                canvas.drawText("Token QR jest identyfikatorem ewidencyjnym, nie dokumentem celnym.", 40f, 720f, body)
                document.finishPage(page)
            }
            file.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return file
    }

    fun exportRegisterCsv(context: Context, items: List<VatQrItem>): File =
        File(context.cacheDir, "vat-qr-export.csv").apply { writeText(exportCsv(items), Charsets.UTF_8) }

    fun exportRegisterJson(context: Context, items: List<VatQrItem>): File =
        File(context.cacheDir, "vat-qr-export.json").apply { writeText(exportJson(items), Charsets.UTF_8) }

    /** Opens the Android share sheet; the user chooses the mail application and recipients. */
    fun shareExport(context: Context, file: File, mimeType: String) {
        require(file.exists() && file.isFile)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.ocrfiles", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Udostępnij ewidencję kodów QR").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun parseQrPayload(rawQr: String): Pair<String, String> {
        val parts = rawQr.trim().split(':')
        require(parts.size == 4 && parts[0] == "OBYWATEL-VATQR" && parts[1] == "1") { "Nieobsługiwany kod QR." }
        return parts[2] to parts[3]
    }
    fun exportJson(items: List<VatQrItem>): String = encode(items).toString(2)

    fun exportCsv(items: List<VatQrItem>): String = buildString {
        appendLine(listOf("item_id","consignment_id","invoice_number_or_order","description","quantity","serial_or_batch","declared_destination","final_recipient","mrn","mass_net_kg","mass_gross_kg","cn_hs_code","dispatch_place","dispatch_date","exit_date","delivery_date","evidence_issuer","issuer_authority","source_document_reference","source_document_sha256","source_document_size_bytes","source_document_mime_type","source_document_added_at","source_verification_status","evidence_classification","qr_token","confirmation_count").joinToString(","))
        items.forEach { item ->
            val cells = listOf(item.itemId,item.consignmentId,item.invoiceNumber,item.description,item.quantity,item.serialOrBatch,
                item.declaredDestination,item.finalRecipient,item.mrn,item.massNetKg,item.massGrossKg,item.cnHsCode,item.dispatchPlace,
                item.dispatchDate,item.exitDate,item.deliveryDate,item.evidenceIssuer,item.issuerAuthority,item.sourceDocumentReference,
                item.sourceDocumentSha256,item.sourceDocumentSizeBytes.toString(),item.sourceDocumentMimeType,item.sourceDocumentAddedAtEpochMillis.toString(),item.sourceVerificationStatus,item.evidenceClassification,item.qrToken,item.confirmations.size.toString())
            appendLine(cells.joinToString(",") { csv(it) })
        }
    }

    /** Prepares a receipt report and shares it with both parties through the Android mail chooser. */
    fun shareReceiptReport(context: Context, items: List<VatQrItem>, expectedRecipient: String, buyerEmail: String, sellerEmail: String) {
        require(items.isNotEmpty() && expectedRecipient.isNotBlank()) { "Brak pozycji lub odbiorcy raportu." }
        val recipients = listOf(buyerEmail.trim(), sellerEmail.trim())
            .filter { it.isNotBlank() && android.util.Patterns.EMAIL_ADDRESS.matcher(it).matches() }.distinct()
        require(recipients.isNotEmpty()) { "Wpisz poprawny adres kupującego lub sprzedawcy." }
        val report = JSONObject(receiptReport(items, expectedRecipient))
            .put("buyerEmail", buyerEmail.trim()).put("sellerEmail", sellerEmail.trim())
        val file = File(context.cacheDir, "raport-odbioru-${System.currentTimeMillis()}.json")
        file.writeText(report.toString(2), Charsets.UTF_8)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.ocrfiles", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_EMAIL, recipients.toTypedArray())
            putExtra(Intent.EXTRA_SUBJECT, "Raport odbioru dostawy eksportowej")
            putExtra(Intent.EXTRA_TEXT, "W załączeniu raport odbioru towarów. Proszę o zachowanie go w dokumentacji transakcji.")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Przekaż raport kupującemu i sprzedawcy").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    fun receiptReport(items: List<VatQrItem>, expectedRecipient: String): String {
        require(expectedRecipient.isNotBlank())
        val rows = items.map { item ->
            val received = item.confirmations.any { it.actorName == expectedRecipient }
            JSONObject().put("itemId", item.itemId).put("consignmentId", item.consignmentId)
                .put("invoiceNumberOrOrder", item.invoiceNumber).put("description", item.description)
                .put("quantity", item.quantity).put("serialOrBatch", item.serialOrBatch)
                .put("declaredDestination", item.declaredDestination).put("finalRecipient", item.finalRecipient)
                .put("mrn", item.mrn).put("massNetKg", item.massNetKg).put("massGrossKg", item.massGrossKg)
                .put("cnHsCode", item.cnHsCode).put("dispatchPlace", item.dispatchPlace)
                .put("dispatchDate", item.dispatchDate).put("exitDate", item.exitDate).put("deliveryDate", item.deliveryDate)
                .put("evidenceIssuer", item.evidenceIssuer).put("issuerAuthority", item.issuerAuthority)
                .put("sourceDocumentReference", item.sourceDocumentReference)
                .put("sourceDocumentSha256", item.sourceDocumentSha256).put("sourceDocumentSizeBytes", item.sourceDocumentSizeBytes)
                .put("sourceDocumentMimeType", item.sourceDocumentMimeType).put("sourceDocumentAddedAtEpochMillis", item.sourceDocumentAddedAtEpochMillis)
                .put("sourceVerificationStatus", item.sourceVerificationStatus)
                .put("evidenceClassification", item.evidenceClassification)
                .put("receivedByExpectedRecipient", received)
                .put("confirmations", JSONArray().also { a -> item.confirmations.forEach { a.put(confirmationJson(it)) } })
        }
        val complete = items.isNotEmpty() && rows.all { it.optBoolean("receivedByExpectedRecipient") }
        return JSONObject().put("reportType","VAT_QR_RECIPIENT_RECEIPT")
            .put("expectedRecipient", expectedRecipient).put("generatedAtEpochMillis", System.currentTimeMillis())
            .put("declaredItemCount", items.size).put("allItemsConfirmed", complete)
            .put("items", JSONArray(rows)).put("legalNotice",
                "Raport ewidencyjny z potwierdzeń aplikacji. Nie jest samodzielnym urzędowym dowodem odprawy celnej ani wyprowadzenia towaru z UE.")
            .toString(2)
    }

    private fun csv(value: String): String = "\"${value.replace("\"", "\"\"")}\""
    private fun confirmationJson(c: VatQrConfirmation) = JSONObject()
        .put("actorId",c.actorId).put("actorName",c.actorName).put("actorRole",c.actorRole.name)
        .put("destination",c.destination).put("confirmedAtEpochMillis",c.confirmedAtEpochMillis)
        .put("evidenceReference",c.evidenceReference).put("statement",c.statement)
        .put("evidenceSha256",c.evidenceSha256).put("evidenceFileSizeBytes",c.evidenceFileSizeBytes)
        .put("evidenceLastModifiedEpochMillis",c.evidenceLastModifiedEpochMillis).put("evidenceMimeType",c.evidenceMimeType)

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun encode(items: List<VatQrItem>) = JSONArray().also { array ->
        items.forEach { item ->
            array.put(JSONObject().put("itemId",item.itemId).put("consignmentId",item.consignmentId)
                .put("invoiceNumber",item.invoiceNumber).put("description",item.description).put("quantity",item.quantity)
                .put("serialOrBatch",item.serialOrBatch).put("declaredDestination",item.declaredDestination)
                .put("finalRecipient",item.finalRecipient).put("qrToken",item.qrToken)
                .put("mrn",item.mrn).put("massNetKg",item.massNetKg).put("massGrossKg",item.massGrossKg)
                .put("cnHsCode",item.cnHsCode).put("dispatchPlace",item.dispatchPlace)
                .put("dispatchDate",item.dispatchDate).put("exitDate",item.exitDate).put("deliveryDate",item.deliveryDate)
                .put("evidenceIssuer",item.evidenceIssuer).put("issuerAuthority",item.issuerAuthority)
                .put("sourceDocumentReference",item.sourceDocumentReference)
                .put("sourceDocumentSha256",item.sourceDocumentSha256).put("sourceDocumentSizeBytes",item.sourceDocumentSizeBytes)
                .put("sourceDocumentMimeType",item.sourceDocumentMimeType).put("sourceDocumentAddedAtEpochMillis",item.sourceDocumentAddedAtEpochMillis)
                .put("sourceVerificationStatus",item.sourceVerificationStatus)
                .put("evidenceClassification",item.evidenceClassification)
                .put("confirmations",JSONArray().also { events -> item.confirmations.forEach { events.put(confirmationJson(it)) } }))
        }
    }

    private fun decode(array: JSONArray): List<VatQrItem> = (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        val events = o.getJSONArray("confirmations")
        VatQrItem(o.getString("itemId"),o.getString("consignmentId"),o.getString("invoiceNumber"),
            o.getString("description"),o.getString("quantity"),o.optString("serialOrBatch"),
            o.getString("declaredDestination"),o.getString("finalRecipient"),o.getString("qrToken"),
            (0 until events.length()).map { j ->
                val e=events.getJSONObject(j)
                VatQrConfirmation(e.getString("actorId"),e.getString("actorName"),VatQrActorRole.valueOf(e.getString("actorRole")),
                    e.getString("destination"),e.getLong("confirmedAtEpochMillis"),e.optString("evidenceReference"),e.optString("statement"),
                    e.optString("evidenceSha256"),e.optLong("evidenceFileSizeBytes"),e.optLong("evidenceLastModifiedEpochMillis"),e.optString("evidenceMimeType"))
            },
            mrn=o.optString("mrn"), massNetKg=o.optString("massNetKg"), massGrossKg=o.optString("massGrossKg"),
            cnHsCode=o.optString("cnHsCode"), dispatchPlace=o.optString("dispatchPlace"),
            dispatchDate=o.optString("dispatchDate"), exitDate=o.optString("exitDate"), deliveryDate=o.optString("deliveryDate"),
            evidenceIssuer=o.optString("evidenceIssuer"), issuerAuthority=o.optString("issuerAuthority"),
            sourceDocumentReference=o.optString("sourceDocumentReference"),
            sourceDocumentSha256=o.optString("sourceDocumentSha256"), sourceDocumentSizeBytes=o.optLong("sourceDocumentSizeBytes"),
            sourceDocumentMimeType=o.optString("sourceDocumentMimeType"), sourceDocumentAddedAtEpochMillis=o.optLong("sourceDocumentAddedAtEpochMillis"),
            sourceVerificationStatus=o.optString("sourceVerificationStatus","niezweryfikowany"),
            evidenceClassification=o.optString("evidenceClassification","pomocniczy"))
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        return cipher.iv + cipher.doFinal(plain)
    }
    private fun decrypt(data: ByteArray): ByteArray {
        require(data.size > 12) { "Brak lub uszkodzona ewidencja QR." }
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data.copyOfRange(0,12)))
        return cipher.doFinal(data.copyOfRange(12,data.size))
    }
    private fun key(): SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS,null) as? SecretKey)?.let { return it }
        val generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}


@androidx.compose.runtime.Composable
internal fun VatQrInventoryScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var items by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(VatQrInventory.load(context)) }
    var selected by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<VatQrItem?>(null) }
    var consignment by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var invoice by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var mrn by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var cnHsCode by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var massNet by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var massGross by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var dispatchPlace by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var dispatchDate by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var exitDate by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var sourceDocumentReference by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var sourceDocumentSha256 by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var sourceDocumentSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    var sourceDocumentMime by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var sourceDocumentAddedAt by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    var evidenceIssuer by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var issuerAuthority by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var verificationStatus by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("niezweryfikowany") }
    var evidenceClassification by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("pomocniczy") }
    var description by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var quantity by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("1") }
    var destination by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var recipient by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var actorId by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var actorName by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var actorRole by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(VatQrActorRole.RECIPIENT) }
    var scanDestination by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var photoReference by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var status by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var pendingPhoto by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<File?>(null) }
    var buyerEmail by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var sellerEmail by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }

    val scanLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        com.journeyapps.barcodescanner.ScanContract()
    ) { result ->
        val raw = result.contents
        if (!raw.isNullOrBlank()) {
            runCatching {
                val event = VatQrInventory.confirmScan(
                    context, raw, actorId, actorName, actorRole, scanDestination,
                    photoReference, "Potwierdzenie odbioru zarejestrowane przez aplikację."
                )
                items = VatQrInventory.load(context)
                selected = event.item
                status = "Zapisano potwierdzenie przedmiotu: ${event.item.description}"
            }.onFailure { status = "Nie zapisano potwierdzenia: ${it.message}" }
        } else status = "Skanowanie anulowane."
    }
    val sourceDocumentLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val directory = File(context.filesDir, "donation-attachments/vat-qr-source-documents").apply { mkdirs() }
                val file = File(directory, "source-${System.currentTimeMillis()}")
                context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
                    ?: error("Nie można odczytać wybranego dokumentu.")
                sourceDocumentReference = file.absolutePath
                sourceDocumentSha256 = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
                sourceDocumentSize = file.length()
                sourceDocumentMime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                sourceDocumentAddedAt = System.currentTimeMillis()
                status = "Zachowano oryginalny plik źródłowy i obliczono SHA-256."
            }.onFailure { status = "Nie dodano dokumentu źródłowego: ${it.message}" }
        }
    }

    val photoLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture()
    ) { saved ->
        val file = pendingPhoto
        photoReference = if (saved && file?.exists() == true) {
            val evidenceDirectory = File(context.noBackupFilesDir, "vat-qr-evidence").apply { mkdirs() }
            val retained = File(evidenceDirectory, file.name)
            file.copyTo(retained, overwrite = true)
            retained.absolutePath
        } else ""
        status = if (photoReference.isNotBlank()) "Dołączono zdjęcie do następnego potwierdzenia." else "Zdjęcie nie zostało zapisane."
    }

    androidx.compose.foundation.layout.Column(
        modifier = androidx.compose.ui.Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
    ) {
        androidx.compose.material3.TextButton(onClick = onBack) { androidx.compose.material3.Text("‹ Powrót") }
        androidx.compose.material3.Text("Ewidencja QR przesyłek VAT", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
        androidx.compose.material3.Text(
            "Rejestruj każdą pozycję już przy zakupie, generuj etykiety QR, zapisuj skany odbioru i przygotowuj listy eksportowe. Skan identyfikuje pozycję i zapisuje zdarzenie — nie zastępuje urzędowego potwierdzenia wywozu.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall
        )
        androidx.compose.material3.OutlinedTextField(consignment, { consignment = it }, label = { androidx.compose.material3.Text("Identyfikator przesyłki") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(invoice, { invoice = it }, label = { androidx.compose.material3.Text("Numer faktury / zamówienia") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.Text("Pola celne i transportowe są opcjonalne — wypełnij je, gdy występują lub są wymagane dla danej procedury.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        androidx.compose.material3.OutlinedTextField(mrn, { mrn = it }, label = { androidx.compose.material3.Text("MRN (jeżeli nadano)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(cnHsCode, { cnHsCode = it }, label = { androidx.compose.material3.Text("Kod CN/HS (jeżeli wymagany)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(massNet, { massNet = it }, label = { androidx.compose.material3.Text("Masa netto kg (jeżeli znana)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(massGross, { massGross = it }, label = { androidx.compose.material3.Text("Masa brutto kg / bagażu (jeżeli znana)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(dispatchPlace, { dispatchPlace = it }, label = { androidx.compose.material3.Text("Miejsce nadania") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(dispatchDate, { dispatchDate = it }, label = { androidx.compose.material3.Text("Data nadania (RRRR-MM-DD)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(exitDate, { exitDate = it }, label = { androidx.compose.material3.Text("Data wyprowadzenia poza UE (jeżeli znana)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(sourceDocumentReference, { sourceDocumentReference = it }, label = { androidx.compose.material3.Text("Odnośnik do źródłowego dokumentu (opcjonalnie)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedButton(onClick = { sourceDocumentLauncher.launch(arrayOf("*/*")) }, modifier = androidx.compose.ui.Modifier.fillMaxWidth()) { androidx.compose.material3.Text("Wybierz oryginalny dokument źródłowy") }
        if (sourceDocumentSha256.isNotBlank()) androidx.compose.material3.Text("SHA-256: ${sourceDocumentSha256} · ${sourceDocumentSize} B · ${sourceDocumentMime}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        if (sourceDocumentReference.isNotBlank()) androidx.compose.material3.TextButton(onClick = {
            runCatching { VatQrInventory.shareExport(context, File(sourceDocumentReference), sourceDocumentMime.ifBlank { "application/octet-stream" }) }
                .onFailure { status = "Nie udostępniono pliku źródłowego: ${it.message}" }
        }) { androidx.compose.material3.Text("Udostępnij oryginalny plik źródłowy") }
        androidx.compose.material3.OutlinedTextField(evidenceIssuer, { evidenceIssuer = it }, label = { androidx.compose.material3.Text("Wystawca dowodu (opcjonalnie)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(issuerAuthority, { issuerAuthority = it }, label = { androidx.compose.material3.Text("Umocowanie wystawcy (opcjonalnie)") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(verificationStatus, { verificationStatus = it }, label = { androidx.compose.material3.Text("Status weryfikacji: niezweryfikowany / zweryfikowany / zakwestionowany") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(evidenceClassification, { evidenceClassification = it }, label = { androidx.compose.material3.Text("Znaczenie: wywóz / doręczenie / pomocniczy / religijny") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(description, { description = it }, label = { androidx.compose.material3.Text("Opis przedmiotu") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(quantity, { quantity = it }, label = { androidx.compose.material3.Text("Ilość") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(destination, { destination = it }, label = { androidx.compose.material3.Text("Deklarowane miejsce przeznaczenia") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.Text("Możesz wpisać państwo, placówkę, Państwo Kościelne, Stolicę Apostolską, Państwo Aria albo religijnie deklarowane miejsce przeznaczenia. Aplikacja zachowuje treść deklaracji wystawcy.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        androidx.compose.material3.OutlinedTextField(recipient, { recipient = it }, label = { androidx.compose.material3.Text("Odbiorca końcowy") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.Button(
            onClick = {
                runCatching {
                    val item = VatQrItem(
                        consignmentId = consignment.trim(), invoiceNumber = invoice.trim(),
                        description = description.trim(), quantity = quantity.trim(),
                        declaredDestination = destination.trim(), finalRecipient = recipient.trim(),
                        mrn = mrn.trim(), massNetKg = massNet.trim(), massGrossKg = massGross.trim(),
                        cnHsCode = cnHsCode.trim(), dispatchPlace = dispatchPlace.trim(), dispatchDate = dispatchDate.trim(), exitDate = exitDate.trim(),
                        sourceDocumentReference = sourceDocumentReference.trim(),
                        sourceDocumentSha256 = sourceDocumentSha256, sourceDocumentSizeBytes = sourceDocumentSize,
                        sourceDocumentMimeType = sourceDocumentMime, sourceDocumentAddedAtEpochMillis = sourceDocumentAddedAt,
                        evidenceIssuer = evidenceIssuer.trim(), issuerAuthority = issuerAuthority.trim(),
                        sourceVerificationStatus = verificationStatus.trim(), evidenceClassification = evidenceClassification.trim()
                    )
                    VatQrInventory.add(context, item)
                    items = VatQrInventory.load(context)
                    selected = item
                    status = "Dodano pozycję i nadano jej unikalny kod QR."
                    description = ""
                }.onFailure { status = "Nie dodano pozycji: ${it.message}" }
            },
            enabled = consignment.isNotBlank() && description.isNotBlank() && destination.isNotBlank() && recipient.isNotBlank(),
            modifier = androidx.compose.ui.Modifier.fillMaxWidth()
        ) { androidx.compose.material3.Text("Zarejestruj przedmiot i wygeneruj QR") }

        androidx.compose.material3.HorizontalDivider()
        androidx.compose.material3.Text("Potwierdzenie odbioru przez skan", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        androidx.compose.material3.OutlinedTextField(actorId, { actorId = it }, label = { androidx.compose.material3.Text("Identyfikator osoby / konta") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(actorName, { actorName = it }, label = { androidx.compose.material3.Text("Imię i nazwisko / nazwa wystawcy") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.Text("Deklarowana rola (niezweryfikowana): ${actorRole.name}")
        androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
            androidx.compose.material3.TextButton(onClick = {
                val roles = VatQrActorRole.entries
                actorRole = roles[(roles.indexOf(actorRole) + 1) % roles.size]
            }) { androidx.compose.material3.Text("Zmień rolę") }
            androidx.compose.material3.TextButton(onClick = {
                val file = File(context.cacheDir, "vat-qr-evidence-${System.currentTimeMillis()}.jpg")
                pendingPhoto = file
                val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.ocrfiles", file)
                photoLauncher.launch(uri)
            }) { androidx.compose.material3.Text("Dodaj zdjęcie") }
        }
        androidx.compose.material3.OutlinedTextField(scanDestination, { scanDestination = it }, label = { androidx.compose.material3.Text("Miejsce skanowania / odbioru — deklarowane") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.Button(
            onClick = {
                scanLauncher.launch(com.journeyapps.barcodescanner.ScanOptions()
                    .setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.QR_CODE)
                    .setPrompt("Zeskanuj kod przedmiotu")
                    .setBeepEnabled(false)
                    .setOrientationLocked(false))
            },
            enabled = actorId.isNotBlank() && actorName.isNotBlank() && scanDestination.isNotBlank(),
            modifier = androidx.compose.ui.Modifier.fillMaxWidth()
        ) { androidx.compose.material3.Text("Skanuj i potwierdź odbiór") }

        androidx.compose.material3.HorizontalDivider()
        androidx.compose.material3.Text("Eksport i raporty", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
            androidx.compose.material3.OutlinedButton(onClick = {
                runCatching { VatQrInventory.shareExport(context, VatQrInventory.exportRegisterCsv(context, items), "text/csv") }
                    .onFailure { status = "Eksport CSV: ${it.message}" }
            }) { androidx.compose.material3.Text("CSV") }
            androidx.compose.material3.OutlinedButton(onClick = {
                runCatching { VatQrInventory.shareExport(context, VatQrInventory.exportRegisterJson(context, items), "application/json") }
                    .onFailure { status = "Eksport JSON: ${it.message}" }
            }) { androidx.compose.material3.Text("JSON") }
        }
        androidx.compose.material3.OutlinedButton(
            onClick = {
                runCatching {
                    val file = File(context.cacheDir, "vat-qr-recipient-report.json")
                    file.writeText(VatQrInventory.receiptReport(items, recipient), Charsets.UTF_8)
                    VatQrInventory.shareExport(context, file, "application/json")
                }.onFailure { status = "Raport: ${it.message}" }
            },
            enabled = items.isNotEmpty() && recipient.isNotBlank(),
            modifier = androidx.compose.ui.Modifier.fillMaxWidth()
        ) { androidx.compose.material3.Text("Raport kompletności odbioru") }

        androidx.compose.material3.OutlinedTextField(buyerEmail, { buyerEmail = it }, label = { androidx.compose.material3.Text("Adres poczty kupującego") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.OutlinedTextField(sellerEmail, { sellerEmail = it }, label = { androidx.compose.material3.Text("Adres poczty sprzedawcy") }, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        androidx.compose.material3.Button(
            onClick = {
                runCatching { VatQrInventory.shareReceiptReport(context, items, recipient, buyerEmail, sellerEmail) }
                    .onFailure { status = "Nie przygotowano raportu do wysłania: ${it.message}" }
            },
            enabled = items.isNotEmpty() && recipient.isNotBlank() && (buyerEmail.isNotBlank() || sellerEmail.isNotBlank()),
            modifier = androidx.compose.ui.Modifier.fillMaxWidth()
        ) { androidx.compose.material3.Text("Przygotuj raport dla kupującego i sprzedawcy") }
        selected?.let { item ->
            androidx.compose.material3.Text("Kod QR: ${item.description}", style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
            val bitmap = androidx.compose.runtime.remember(item.itemId) { VatQrInventory.createQrBitmap(item, 512).asImageBitmap() }
            androidx.compose.foundation.Image(bitmap, contentDescription = "Kod QR przedmiotu ${item.description}",
                modifier = androidx.compose.ui.Modifier.size(220.dp).align(androidx.compose.ui.Alignment.CenterHorizontally))
            androidx.compose.material3.OutlinedButton(onClick = {
                runCatching { VatQrInventory.shareExport(context, VatQrInventory.exportQrPng(context, item), "image/png") }
                    .onFailure { status = "Eksport PNG: ${it.message}" }
            }, modifier = androidx.compose.ui.Modifier.fillMaxWidth()) { androidx.compose.material3.Text("Eksportuj kod QR PNG") }
            androidx.compose.material3.OutlinedButton(onClick = {
                runCatching { VatQrInventory.shareExport(context, VatQrInventory.exportQrPdf(context, listOf(item)), "application/pdf") }
                    .onFailure { status = "Eksport PDF: ${it.message}" }
            }, modifier = androidx.compose.ui.Modifier.fillMaxWidth()) { androidx.compose.material3.Text("Eksportuj etykietę PDF") }
        }
        androidx.compose.material3.Text("Zarejestrowane przedmioty: ${items.size}")
        items.forEach { item ->
            androidx.compose.material3.Card(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { selected = item }) {
                androidx.compose.foundation.layout.Column(modifier = androidx.compose.ui.Modifier.padding(12.dp)) {
                    androidx.compose.material3.Text(item.description, style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
                    androidx.compose.material3.Text("Przesyłka: ${item.consignmentId} · Ilość: ${item.quantity}")
                    androidx.compose.material3.Text("Miejsce deklarowane: ${item.declaredDestination}")
                    androidx.compose.material3.Text("Potwierdzenia skanem: ${item.confirmations.size}")
                }
            }
        }
        if (status.isNotBlank()) androidx.compose.material3.Text(status, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
    }
}
