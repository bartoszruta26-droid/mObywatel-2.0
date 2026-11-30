// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

/** QR inventory for humanitarian/export consignments. QR codes identify records; they do not prove customs exit. */
internal enum class VatQrActorRole { BUYER, CARRIER, RECIPIENT, BISHOP, APOSTLE, CHURCH_REPRESENTATIVE, PRESIDENT, DEPUTY, WITNESS, ORGANIZATION }

internal data class VatQrConfirmation(
    val actorId: String,
    val actorName: String,
    val actorRole: VatQrActorRole,
    val destination: String,
    val confirmedAtEpochMillis: Long,
    val evidenceReference: String = "",
    val statement: String = ""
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
    val confirmations: List<VatQrConfirmation> = emptyList()
)

internal data class VatQrScanResult(val item: VatQrItem, val confirmation: VatQrConfirmation)

/**
 * The encrypted local register stores item-level identities and append-only receipt events.
 * A QR payload is an opaque record token, not a customs MRN or a statement that export occurred.
 */
internal object VatQrInventory {
    private const val FILE_NAME = "vat_qr_inventory.enc"
    private const val KEY_ALIAS = "obywatel_vat_qr_aes"

    fun load(context: Context): List<VatQrItem> = runCatching { decode(decrypt(File(context.noBackupFilesDir, FILE_NAME).readBytes())) }
        .getOrElse { emptyList() }

    fun save(context: Context, items: List<VatQrItem>) {
        require(items.map { it.itemId }.distinct().size == items.size) { "Powtórzony identyfikator przedmiotu." }
        require(items.map { it.qrToken }.distinct().size == items.size) { "Powtórzony token QR." }
        val target = File(context.noBackupFilesDir, FILE_NAME)
        val temporary = File(context.noBackupFilesDir, "$FILE_NAME.tmp")
        temporary.writeBytes(encrypt(encode(items)))
        check(temporary.renameTo(target)) { "Nie udało się atomowo zapisać ewidencji QR." }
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
        val event = VatQrConfirmation(actorId, actorName, role, destination, System.currentTimeMillis(), evidenceReference, statement)
        val updated = item.copy(confirmations = item.confirmations + event)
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

    fun exportRegisterCsv(context: Context, items: List<VatQrItem>): File =
        File(context.cacheDir, "vat-qr-export.csv").apply { writeText(exportCsv(items), Charsets.UTF_8) }

    fun exportRegisterJson(context: Context, items: List<VatQrItem>): File =
        File(context.cacheDir, "vat-qr-export.json").apply { writeText(exportJson(items), Charsets.UTF_8) }

    /** Opens the Android share sheet; the user chooses the mail application and recipients. */
    fun shareExport(context: Context, file: File, mimeType: String) {
        require(file.exists() && file.isFile)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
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
        appendLine(listOf("item_id","consignment_id","invoice_number","description","quantity","serial_or_batch","declared_destination","final_recipient","qr_token","confirmation_count").joinToString(","))
        items.forEach { item ->
            val cells = listOf(item.itemId,item.consignmentId,item.invoiceNumber,item.description,item.quantity,item.serialOrBatch,
                item.declaredDestination,item.finalRecipient,item.qrToken,item.confirmations.size.toString())
            appendLine(cells.joinToString(",") { csv(it) })
        }
    }

    fun receiptReport(items: List<VatQrItem>, expectedRecipient: String): String {
        require(expectedRecipient.isNotBlank())
        val rows = items.map { item ->
            val received = item.confirmations.any { it.actorRole == VatQrActorRole.RECIPIENT && it.actorName == expectedRecipient }
            JSONObject().put("itemId", item.itemId).put("description", item.description)
                .put("quantity", item.quantity).put("receivedByExpectedRecipient", received)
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

    private fun encode(items: List<VatQrItem>) = JSONArray().also { array ->
        items.forEach { item ->
            array.put(JSONObject().put("itemId",item.itemId).put("consignmentId",item.consignmentId)
                .put("invoiceNumber",item.invoiceNumber).put("description",item.description).put("quantity",item.quantity)
                .put("serialOrBatch",item.serialOrBatch).put("declaredDestination",item.declaredDestination)
                .put("finalRecipient",item.finalRecipient).put("qrToken",item.qrToken)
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
                    e.getString("destination"),e.getLong("confirmedAtEpochMillis"),e.optString("evidenceReference"),e.optString("statement"))
            })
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
