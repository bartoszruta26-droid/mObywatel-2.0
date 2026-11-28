// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android.documentprocessing

import kotlinx.coroutines.CancellationException

/**
 * Runs a preferred OCR provider first and falls back to a second on-device
 * engine when the primary result is empty, too short, or has low confidence.
 * Cancellation is always propagated and is never converted into fallback work.
 */
internal class FallbackTextRecognizerEngine(
    private val primary: TextRecognizerEngine,
    private val fallback: TextRecognizerEngine,
    private val minimumNonWhitespaceCharacters: Int = 2,
    private val minimumAverageConfidence: Float = 0.35f
) : TextRecognizerEngine {
    init {
        require(minimumNonWhitespaceCharacters >= 1)
        require(minimumAverageConfidence in 0f..1f)
    }

    override suspend fun recognize(input: ProcessingInput): OcrText {
        val primaryResult = try {
            primary.recognize(input)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return fallback.recognize(input)
        }

        return if (isUsable(primaryResult)) primaryResult else fallback.recognize(input)
    }

    private fun isUsable(result: OcrText): Boolean {
        if (result.text.count { !it.isWhitespace() } < minimumNonWhitespaceCharacters) {
            return false
        }
        val confidences = result.blocks.flatMap { block -> block.lines }
            .mapNotNull { it.confidence }
        if (confidences.isNotEmpty() &&
            confidences.average() < minimumAverageConfidence.toDouble()
        ) {
            return false
        }
        return true
    }
}
