// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CivicAgreementPdfExportTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val documentId = CivicInterventionAgreementRenderer.DOCUMENT_ID
    private val asset: JSONObject
        get() = context.assets.open("content/documents/official/$documentId.json")
            .bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }

    @Before fun initializePdfBoxResources() {
        PDFBoxResourceLoader.init(context)
    }

    private fun marker(index: Int) = "Pole" + index.toString().padStart(2, '0') + "Żółć"
    private fun values() = (0..26).associate { "f$it" to marker(it) }
    private fun compact(text: String) = text.replace(Regex("\\s+"), "")
    private fun occurrences(text: String, value: String) = Regex(Regex.escape(value)).findAll(text).count()

    private fun model(values: Map<String, String>): OfficialTemplateText {
        val source = asset
        return CivicInterventionAgreementRenderer.render(
            source.getString("templateMarkdown"), values, source.getString("note")
        )
    }

    private fun write(file: File, values: Map<String, String>, document: OfficialTemplateText?) {
        DocumentPdfRenderer.write(context, Uri.fromFile(file), asset.getString("title"),
            "Kontrola PDF 379", documentId, values, document)
    }

    private fun extractedText(pdf: PDDocument, page: Int? = null): String =
        PDFTextStripper().apply {
            sortByPosition = true
            lineSeparator = "\n"
            if (page != null) {
                startPage = page
                endPage = page
            }
        }.getText(pdf)

    @Test fun exportsAll27ValuesNoticeSevenSectionsAndBothSignaturePlaces() {
        val fields = values().toMutableMap().apply {
            this["f10"] = marker(10) + "\nLINIAPIERWSZA\nLINIADRUGA"
        }
        val document = model(fields)
        val file = File.createTempFile("civic-pdf-fields-", ".pdf", context.cacheDir)
        try {
            write(file, fields, document)
            assertTrue(file.length() > 100)
            PDDocument.load(file).use { pdf ->
                assertTrue(pdf.numberOfPages >= 1)
                val text = extractedText(pdf)
                val normalized = compact(text)
                fields.values.forEach { value ->
                    var previousPosition = -1
                    value.lineSequence().forEach { inputLine ->
                        val position = normalized.indexOf(compact(inputLine))
                        assertTrue("Missing value line: $inputLine", position >= 0)
                        assertTrue("Value lines are out of order: $value", position > previousPosition)
                        previousPosition = position
                    }
                }
                (0..26).forEach {
                    assertEquals("Duplicated or missing field f$it",
                        if (it == 18) 2 else 1, occurrences(normalized, marker(it)))
                }
                (1..7).forEach {
                    assertEquals("Duplicated or missing section $it", 1, occurrences(normalized, "§$it."))
                }
                assertTrue(normalized.contains(compact(asset.getString("note"))))
                // A page header/footer may separate input lines. Each input newline
                // must still produce its own line, exactly once and in input order.
                val extractedLines = text.lineSequence().map { it.trim() }.toList()
                assertEquals(1, extractedLines.count { it == "LINIAPIERWSZA" })
                assertEquals(1, extractedLines.count { it == "LINIADRUGA" })
                assertEquals(1, occurrences(normalized, "PodpisstronyA"))
                assertEquals(1, occurrences(normalized, "PodpisstronyB"))
                assertTrue(normalized.indexOf("PodpisstronyA") < normalized.indexOf(marker(25)))
                assertTrue(normalized.indexOf(marker(25)) < normalized.indexOf("PodpisstronyB"))
                assertTrue(normalized.indexOf("PodpisstronyB") < normalized.indexOf(marker(26)))
                assertFalse(text.contains("Podpis osoby uprawnionej"))
                assertFalse(text.contains("Pieczęć — jeżeli wymagana"))
            }
        } finally {
            file.delete()
        }
    }

    @Test fun longDescriptionsArePagedOnceAndKeepTheLastParagraphAndSignatures() {
        fun paragraphMarker(index: Int) = "AKAPIT" + index.toString().padStart(3, '0') + "Ż"
        val description = (1..140).joinToString("\n") {
            paragraphMarker(it) + " — Zażółć gęślą jaźń. " +
                "Opis okoliczności i wykonanych czynności pozostaje w całości. ".repeat(3)
        } + "\nCIĄGBEZSPACJI\n" + "Q".repeat(1800) + "\nKONIECOPISU379"
        val fields = values().toMutableMap().apply { this["f10"] = marker(10) + "\n" + description }
        val file = File.createTempFile("civic-pdf-long-", ".pdf", context.cacheDir)
        try {
            write(file, fields, model(fields))
            PDDocument.load(file).use { pdf ->
                assertTrue("Long text must span multiple pages", pdf.numberOfPages > 1)
                for (page in pdf.pages) {
                    assertEquals(595f, page.mediaBox.width, 0.01f)
                    assertEquals(842f, page.mediaBox.height, 0.01f)
                }
                val text = extractedText(pdf)
                val normalized = compact(text)
                (0..26).forEach {
                    assertEquals("Duplicated or missing field f$it",
                        if (it == 18) 2 else 1, occurrences(normalized, marker(it)))
                }
                (1..140).forEach {
                    assertEquals("Duplicated or missing paragraph $it",
                        1, occurrences(normalized, paragraphMarker(it)))
                }
                assertEquals("Unbroken text was truncated or repeated", 1800, occurrences(text, "Q"))
                assertEquals(1, occurrences(normalized, "KONIECOPISU379"))
                (1..7).forEach { assertEquals(1, occurrences(normalized, "§$it.")) }
                assertTrue(normalized.indexOf("§3.") > normalized.indexOf("KONIECOPISU379"))
                assertTrue(compact(extractedText(pdf, pdf.numberOfPages)).contains(marker(26)))
            }
        } finally {
            file.delete()
        }
    }

    @Test fun missingOrEmptyModelFailsBeforeChangingTheDestination() {
        val file = File.createTempFile("civic-pdf-closed-", ".pdf", context.cacheDir)
        val original = "NIE ZMIENIAĆ PLIKU".toByteArray(Charsets.UTF_8)
        try {
            file.writeBytes(original)
            listOf<OfficialTemplateText?>(null, OfficialTemplateText(" \n")).forEach { document ->
                assertThrows(IllegalArgumentException::class.java) {
                    write(file, values(), document)
                }
                assertArrayEquals(original, file.readBytes())
            }
        } finally {
            file.delete()
        }
    }

    @Test fun ordinaryExportKeepsItsFieldsAndExistingSignatureFooter() {
        val file = File.createTempFile("ordinary-pdf-regression-", ".pdf", context.cacheDir)
        try {
            DocumentPdfRenderer.write(context, Uri.fromFile(file), "Wydruk kontrolny",
                "Kontrola PDF 379", "official", linkedMapOf("Pole kontrolne" to "Zwykły tekst Żółć"))
            PDDocument.load(file).use { pdf ->
                assertEquals(1, pdf.numberOfPages)
                val text = extractedText(pdf)
                assertTrue(text.contains("Pole kontrolne"))
                assertTrue(text.contains("Zwykły tekst Żółć"))
                assertTrue(text.contains("Podpis osoby uprawnionej"))
                assertTrue(text.contains("Pieczęć — jeżeli wymagana"))
                assertFalse(text.contains("§ 1. Strony porozumienia"))
            }
        } finally {
            file.delete()
        }
    }
}

