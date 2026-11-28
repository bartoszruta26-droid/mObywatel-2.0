// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android.documentprocessing

import android.graphics.Bitmap
import com.paddle.ocr.PaddleOCR
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Adapter from the isolated Paddle PP-OCRv6 Android SDK to the app's
 * provider-neutral OCR contract. The PaddleOCR instance is owned by the
 * caller and must be released when the model session is no longer needed.
 *
 * The SDK returns quadrilateral coordinates in source-bitmap pixels. This
 * adapter maps them to axis-aligned bounds while retaining reading order.
 */
internal class PaddleOcrTextRecognizerEngine(
    private val ocr: PaddleOCR
) : TextRecognizerEngine {
    private val inferenceMutex = Mutex()

    suspend fun release() {
        inferenceMutex.withLock { ocr.release() }
    }

    override suspend fun recognize(input: ProcessingInput): OcrText {
        val bitmapInput = input as? BitmapProcessingInput
            ?: throw IllegalArgumentException(
                "PaddleOCR wymaga wejścia BitmapProcessingInput."
            )
        require(!bitmapInput.bitmap.isRecycled) {
            "Nie można analizować zwolnionego obrazu."
        }

        return inferenceMutex.withLock {
            val result = ocr.recognize(bitmapInput.bitmap)
            val lines = result.results.mapNotNull { item ->
                val text = item.text.trim()
                if (text.isEmpty()) return@mapNotNull null
                val points = item.box.points
                val bounds = if (points.isEmpty()) null else TextBounds(
                    left = points.minOf { it.x },
                    top = points.minOf { it.y },
                    right = points.maxOf { it.x },
                    bottom = points.maxOf { it.y }
                )
                OcrLine(
                    text = text,
                    confidence = item.confidence.takeIf { it.isFinite() }?.coerceIn(0f, 1f),
                    bounds = bounds
                )
            }
            OcrText(
                text = lines.joinToString("\n") { it.text },
                blocks = lines.map { OcrBlock(lines = listOf(it), bounds = it.bounds) }
            )
        }
    }
}
