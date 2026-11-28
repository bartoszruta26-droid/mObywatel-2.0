// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android.documentprocessing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FallbackTextRecognizerEngineTest {
    private val sourceDescriptor = DocumentSourceDescriptor("test:page", "image/png")
    private val input = object : ProcessingInput { override val source: DocumentSourceDescriptor = sourceDescriptor }

    @Test
    fun usesPrimaryWhenResultIsUsable() = runBlocking {
        val engine = FallbackTextRecognizerEngine(
            primary = TextRecognizerEngine { OcrText("Czytelny tekst") },
            fallback = TextRecognizerEngine { error("Fallback must not run") }
        )
        assertEquals("Czytelny tekst", engine.recognize(input).text)
    }

    @Test
    fun fallsBackWhenPrimaryResultIsEmpty() = runBlocking {
        val engine = FallbackTextRecognizerEngine(
            primary = TextRecognizerEngine { OcrText("") },
            fallback = TextRecognizerEngine { OcrText("Tekst zastępczy") }
        )
        assertEquals("Tekst zastępczy", engine.recognize(input).text)
    }

    @Test
    fun fallsBackWhenPrimaryConfidenceIsTooLow() = runBlocking {
        val engine = FallbackTextRecognizerEngine(
            primary = TextRecognizerEngine {
                OcrText("ab", blocks = listOf(OcrBlock(listOf(OcrLine("ab", 0.1f)))))
            },
            fallback = TextRecognizerEngine { OcrText("Poprawiony wynik") }
        )
        assertEquals("Poprawiony wynik", engine.recognize(input).text)
    }

    @Test
    fun fallsBackWhenPrimaryThrowsOrdinaryFailure() = runBlocking {
        val engine = FallbackTextRecognizerEngine(
            primary = TextRecognizerEngine { throw IllegalStateException("model unavailable") },
            fallback = TextRecognizerEngine { OcrText("Wynik ML Kit") }
        )
        assertEquals("Wynik ML Kit", engine.recognize(input).text)
    }

    @Test
    fun cancellationIsNotSwallowed(): Unit = runBlocking {
        val engine = FallbackTextRecognizerEngine(
            primary = TextRecognizerEngine { throw CancellationException("cancelled") },
            fallback = TextRecognizerEngine { error("Fallback must not run") }
        )
        assertThrows(CancellationException::class.java) { runBlocking { engine.recognize(input) } }
    }
}
