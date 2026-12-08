// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

internal const val QR_BRAND_NONE = "none"
internal const val QR_BRAND_STATE = "state"
internal const val QR_BRAND_FILE = "file"
internal const val QR_LOGO_MIN_PERCENT = 5
internal const val QR_LOGO_DEFAULT_PERCENT = 9
internal const val QR_LOGO_MAX_PERCENT = 20

internal fun qrLogoPercent(value: Int): Int = value.coerceIn(QR_LOGO_MIN_PERCENT, QR_LOGO_MAX_PERCENT)

internal fun loadQrLogo(context: Context, uri: Uri): Bitmap {
    val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: error("Nie udało się odczytać obrazu.")
    require(source.width > 0 && source.height > 0) { "Nieprawidłowy plik obrazu." }
    val scale = minOf(1f, 1024f / maxOf(source.width, source.height))
    return if (scale < 1f) Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true) else source
}

/**
 * Generuje kod QR z korekcją błędów H i umieszcza znak graficzny centralnie.
 * Logo ma regulowany rozmiar i białe pole ochronne. Każdy wynik z nakładką
 * musi przejść lokalne dekodowanie; skanowanie z aparatu nadal wymaga testu.
 */
internal fun generateBrandedQr(
    context: Context, payload: String, branding: String, uploadedLogo: Bitmap?,
    libraryLogo: Bitmap? = null, logoPercent: Int = QR_LOGO_DEFAULT_PERCENT
): Bitmap {
    require(payload.isNotBlank()) { "Treść kodu QR jest pusta." }
    val logo = when (branding) {
        QR_BRAND_STATE -> libraryLogo ?: requireNotNull(BitmapFactory.decodeResource(context.resources, R.drawable.institutions_eagle_emblem)) {
            "Nie można wczytać godła."
        }
        QR_BRAND_FILE -> requireNotNull(uploadedLogo) { "Wybierz plik z logo." }
        else -> null
    }
    val hints = mapOf<EncodeHintType, Any>(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
        EncodeHintType.MARGIN to 4,
        EncodeHintType.CHARACTER_SET to "UTF-8"
    )
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 1000, 1000, hints)
    val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(matrix.width * matrix.height) { index ->
        if (matrix[index % matrix.width, index / matrix.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    bitmap.setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
    if (logo != null) {
        val canvas = Canvas(bitmap)
        val side = matrix.width * qrLogoPercent(logoPercent) / 100f
        val padding = matrix.width * 0.018f
        val box = side + padding * 2f
        val left = (matrix.width - box) / 2f
        val top = (matrix.height - box) / 2f
        val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(left, top, left + box, top + box), box * 0.12f, box * 0.12f, backgroundPaint)
        val scale = side / maxOf(logo.width, logo.height).toFloat()
        val width = logo.width * scale
        val height = logo.height * scale
        val destination = RectF(
            (matrix.width - width) / 2f,
            (matrix.height - height) / 2f,
            (matrix.width + width) / 2f,
            (matrix.height + height) / 2f
        )
        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(logo, null, destination, logoPaint)
        bitmap.getPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        val decoded = runCatching {
            val source = com.google.zxing.RGBLuminanceSource(matrix.width, matrix.height, pixels)
            val binary = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source))
            com.google.zxing.qrcode.QRCodeReader().decode(binary).text
        }.getOrNull()
        if (decoded != payload) {
            bitmap.recycle()
            error("Kod z grafiką jest nieczytelny. Zmniejsz rozmiar znaku.")
        }
    }
    return bitmap
}

internal data class ContactImageQrFrame(val index: Int, val total: Int, val transferId: String, val payload: String, val bitmap: Bitmap)

/** Kompresuje obrazy do miniatur i dzieli transfer na ponumerowane klatki QR. */
internal object ContactImageQrTransfer {
    private const val CHUNK_SIZE = 420
    private const val MAX_IMAGE_BYTES = 720

    private fun compactJpeg(source: ByteArray): ByteArray {
        require(source.isNotEmpty()) { "Obraz jest pusty." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(source, 0, source.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Nieprawidłowy obraz." }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(source, 0, source.size,
            BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 })
            ?: error("Nie można zdekodować obrazu.")
        val scale = minOf(1f, 128f / maxOf(decoded.width, decoded.height).coerceAtLeast(1).toFloat())
        val thumbnail = if (scale < 1f) Bitmap.createScaledBitmap(decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true) else decoded
        if (thumbnail !== decoded) decoded.recycle()
        return try {
            var quality = 48
            var bytes = java.io.ByteArrayOutputStream().use { out -> thumbnail.compress(Bitmap.CompressFormat.JPEG, quality, out); out.toByteArray() }
            while (bytes.size > MAX_IMAGE_BYTES && quality > 20) {
                quality -= 5
                bytes = java.io.ByteArrayOutputStream().use { out -> thumbnail.compress(Bitmap.CompressFormat.JPEG, quality, out); out.toByteArray() }
            }
            require(bytes.size <= MAX_IMAGE_BYTES) { "Nie udało się zmniejszyć obrazu do limitu transmisji QR." }
            bytes
        } finally {
            if (thumbnail !== decoded && !thumbnail.isRecycled) thumbnail.recycle()
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    fun createFrames(logo: ByteArray?, photo: ByteArray?): List<ContactImageQrFrame> {
        require(logo != null || photo != null) { "Wybierz logo lub zdjęcie." }
        val imageParts = buildList {
            logo?.let { add("logo=" + android.util.Base64.encodeToString(compactJpeg(it), android.util.Base64.NO_WRAP)) }
            photo?.let { add("photo=" + android.util.Base64.encodeToString(compactJpeg(it), android.util.Base64.NO_WRAP)) }
        }
        val transferPayload = "BCARDIMG1\n" + imageParts.joinToString("\n")
        val transferId = java.util.UUID.randomUUID().toString().take(8)
        val chunks = transferPayload.chunked(CHUNK_SIZE)
        require(chunks.size <= 16) { "Obrazy wymagają zbyt wielu kodów QR." }
        return chunks.mapIndexed { index, chunk ->
            val qrPayload = "BCARDIMG1|$transferId|\${index + 1}|\${chunks.size}|$chunk"
            val hints = mapOf<EncodeHintType, Any>(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
                EncodeHintType.MARGIN to 4,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(qrPayload, BarcodeFormat.QR_CODE, 720, 720, hints)
            val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
            ContactImageQrFrame(index + 1, chunks.size, transferId, qrPayload, bitmap)
        }
    }

    /** Łączy wszystkie zeskanowane klatki z jednego transferu. */
    fun assemble(scannedFrames: List<String>): Map<String, ByteArray> {
        require(scannedFrames.isNotEmpty()) { "Nie zeskanowano żadnej klatki QR." }
        val parsed = scannedFrames.map { raw ->
            val parts = raw.split("|", limit = 5)
            require(parts.size == 5 && parts[0] == "BCARDIMG1") { "To nie jest klatka obrazu wizytówki." }
            val index = parts[2].toIntOrNull() ?: error("Nieprawidłowy numer klatki.")
            val total = parts[3].toIntOrNull() ?: error("Nieprawidłowa liczba klatek.")
            require(total in 1..16 && index in 1..total) { "Nieprawidłowa numeracja klatek." }
            Triple(parts[1], index to total, parts[4])
        }
        require(parsed.map { it.first }.distinct().size == 1) { "Zeskanowano klatki z różnych transferów." }
        val totals = parsed.map { it.second.second }.distinct()
        require(totals.size == 1) { "Niezgodna liczba klatek." }
        val unique = parsed.associate { it.second.first to it.third }
        val total = totals.single()
        require(unique.size == total && (1..total).all { it in unique }) {
            "Brakuje klatek QR: zeskanuj wszystkie $total części."
        }
        val combined = (1..total).joinToString("") { unique.getValue(it) }
        val lines = combined.split("\n")
        require(lines.firstOrNull() == "BCARDIMG1") { "Nieprawidłowy nagłówek transmisji." }
        return lines.drop(1).filter { it.isNotBlank() }.associate { line ->
            val key = line.substringBefore("=")
            require(key in setOf("logo", "photo") && line.contains("=")) { "Nieznany rodzaj obrazu." }
            key to java.util.Base64.getDecoder().decode(line.substringAfter("="))
        }
    }
}

