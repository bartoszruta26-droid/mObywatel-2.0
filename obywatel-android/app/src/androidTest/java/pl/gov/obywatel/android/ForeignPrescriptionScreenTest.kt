// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ForeignPrescriptionScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var originalRecords: Map<String, String>

    @Before
    fun resetTestData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("medical_doctor_directory", Context.MODE_PRIVATE)
            .edit().clear().commit()
        originalRecords = InternationalMedicalCertificateStore.loadStrict(context)
        InternationalMedicalCertificateRecords.delete(context, "foreign-prescription-single")
    }

    @After
    fun restorePrescriptionRecords() {
        if (::originalRecords.isInitialized) {
            InternationalMedicalCertificateStore.save(
                ApplicationProvider.getApplicationContext<Context>(), originalRecords
            )
        }
    }

    @Test
    fun editorRendersPrescriptionFieldsAndActions() {
        composeRule.setContent {
            MaterialTheme {
                ForeignPrescriptionEditorScreen(onBack = {})
            }
        }

        composeRule.onNodeWithText("Recepta zagraniczna").assertIsDisplayed()
        composeRule.onNodeWithText("Dane lekarza").assertIsDisplayed()
        composeRule.onNodeWithText("Dane pacjenta, produktu leczniczego i wystawcy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nome completo do paciente").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Endereço do paciente").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Język tłumaczenia: Polish").performScrollTo().performClick()
        composeRule.onNodeWithText("English").performScrollTo().performClick()
        composeRule.onNodeWithText("Język tłumaczenia: English").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Język oryginału: Portuguese").performScrollTo().performClick()
        composeRule.onNodeWithText("Polish").performScrollTo().performClick()
        composeRule.onNodeWithText("Język oryginału: Polish").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pełne imię i nazwisko pacjenta").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Adres pacjenta").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nazwa powszechnie stosowana (INN)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Dane kontaktowe wystawcy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Przetłumacz automatycznie").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Zapisz receptę").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Eksportuj PDF dwujęzyczny").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun prescriptionPdfBuildsAsAPrintableBilingualPdf() {
        val bytes = createBilingualMedicalCertificatePdf(
            sourceLanguage = "pt",
            targetLanguage = "pl",
            fields = listOf(
                MedicalCertificatePdfField(
                    sourceLabel = "International nonproprietary name (INN)",
                    sourceValue = "amoxicillin",
                    targetLabel = "Nazwa powszechnie stosowana",
                    targetValue = "amoksycylina"
                )
            ),
            doctorName = "Dr Example",
            doctorPractice = "Example practice",
            doctorAddress = "São Paulo, Brazil",
            doctorRegister = "CRM-SP 101458; RQE 45010",
            doctorContact = "doctor@example.test",
            doctorQualifications = "Medical Doctor",
            doctorSpecialty = "Family Medicine",
            sideBySideFields = true,
            documentTitle = "FOREIGN PRESCRIPTION / RECEPTA ZAGRANICZNA",
            issuerHeading = "PRESCRIBER / WYSTAWCA RECEPTY",
            signatureCaption = "Prescriber's handwritten signature (sign after printing)",
            stampCaption = "Prescriber's stamp"
        )
        assertTrue(bytes.size > 500)
        assertTrue(String(bytes.copyOfRange(0, 5), Charsets.US_ASCII) == "%PDF-")
    }

    @Test
    fun completeForeignPrescriptionFitsOneA4PageWithVisibleFooter() {
        val fields = listOf(
            Triple("patientName", "Maria Exemplo", "Maria Exemplo"),
            Triple("patientAddress", "Rua Exemplo 12, São Paulo", "Rua Exemplo 12, São Paulo"),
            Triple("medicineInn", "Substância A", "Substancja A"),
            Triple("medicineBrand", "Exemplo", "Exemplo"),
            Triple("medicineForm", "Comprimidos", "Tabletki"),
            Triple("medicineStrength", "10 mg", "10 mg"),
            Triple("medicineQuantity", "1 embalagem", "1 opakowanie"),
            Triple("medicineDosage", "Conforme instruções do prescritor", "Zgodnie z instrukcją wystawcy"),
            Triple("issueDate", "2026-12-25", "2026-12-25"),
            Triple("prescriberName", "Dr Example", "Dr Example"),
            Triple("prescriberQualifications", "Médico", "Lekarz"),
            Triple("prescriberSpecialty", "Medicina de família", "Medycyna rodzinna"),
            Triple("prescriberPractice", "Clínica Exemplo", "Klinika Przykład"),
            Triple("prescriberContact", "doctor@example.test", "doctor@example.test"),
            Triple("prescriberAddress", "Rua Exemplo 10, São Paulo", "Rua Exemplo 10, São Paulo"),
            Triple("prescriberCountry", "Brasil", "Brazylia"),
            Triple("prescriberRegister", "CRM-SP 101458", "CRM-SP 101458")
        ).map { (key, original, translation) ->
            MedicalCertificatePdfField(
                requireNotNull(foreignPrescriptionLabel(key, "pt")), original,
                requireNotNull(foreignPrescriptionLabel(key, "pl")), translation
            )
        }
        val bytes = createBilingualMedicalCertificatePdf(
            sourceLanguage = "pt",
            targetLanguage = "pl",
            fields = fields,
            doctorName = "Dr Example",
            doctorPractice = "Clínica Exemplo",
            doctorAddress = "Rua Exemplo 10, São Paulo, Brasil",
            doctorRegister = "CRM-SP 101458",
            doctorContact = "doctor@example.test",
            doctorQualifications = "Médico",
            doctorSpecialty = "Medicina de família",
            sideBySideFields = true,
            documentTitle = "FOREIGN PRESCRIPTION / RECEPTA ZAGRANICZNA",
            issuerHeading = "PRESCRIBER / WYSTAWCA RECEPTY",
            signatureCaption = "Prescriber's handwritten signature (sign after printing)",
            stampCaption = "Prescriber identification / stamp details"
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = java.io.File.createTempFile("prescription-a4-", ".pdf", context.cacheDir)
        try {
            file.writeBytes(bytes)
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(descriptor).use { renderer ->
                assertEquals("Complete prescription must fit on one page", 1, renderer.pageCount)
                renderer.openPage(0).use { page ->
                    assertEquals(595, page.width)
                    assertEquals(842, page.height)
                    val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                    try {
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        // Detect full-width separators, excluding the header and stamp.
                        val rules = (115 until 650).filter { y ->
                            (30..564 step 8).count { x -> Color.red(bitmap.getPixel(x, y)) < 230 } >= 63
                        }
                        val starts = rules.filter { it - 1 !in rules }
                        assertEquals("One separator per field", fields.size, starts.size)
                        for (start in starts) {
                            val end = rules.last { it in start..(start + 2) }
                            for (y in listOf(start - 1, end + 1)) {
                                val touchesText = (28..566).any { x ->
                                    x !in 294..301 && Color.red(bitmap.getPixel(x, y)) < 160
                                }
                                assertTrue("Text touches separator at row $start", !touchesText)
                            }
                        }
                        // Below the table only the prescriber's signature line remains on the left.
                        val signatureLines = (rules.last() + 10 until 810).filter { y ->
                            (32..219 step 6).all { x -> Color.red(bitmap.getPixel(x, y)) < 240 }
                        }
                        assertEquals(1, signatureLines.count { it - 1 !in signatureLines })
                        // The page number is centered below the content at a baseline of 826 pt.
                        val footerHasInk = (815 until 835).any { y ->
                            (page.width / 2 - 12 until page.width / 2 + 12).any { x ->
                                Color.red(bitmap.getPixel(x, y)) < 128
                            }
                        }
                        assertTrue("Centered footer must be visibly rendered", footerHasInk)
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun bilingualPdfPaginatesManyShortFields() {
        val fields = List(55) { index ->
            MedicalCertificatePdfField("Source item $index", "Original value $index", "Pole $index", "Wartość $index")
        }
        assertTrue(pdfPageCount(fields) > 1)
    }

    @Test
    fun bilingualPdfPaginatesOneOversizedFieldAcrossMultiplePages() {
        val field = MedicalCertificatePdfField(
            "Source", "Example original text ".repeat(600),
            "Translation", "Przykładowy tekst tłumaczenia ".repeat(600)
        )
        assertTrue("Long bilingual field must span multiple pages", pdfPageCount(listOf(field)) > 2)
    }

    private fun pdfPageCount(fields: List<MedicalCertificatePdfField>): Int {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bytes = createBilingualMedicalCertificatePdf(
            sourceLanguage = "en",
            targetLanguage = "pl",
            fields = fields,
            sideBySideFields = true,
            documentTitle = "BILINGUAL TEXT"
        )
        val file = java.io.File.createTempFile("bilingual-pagination-", ".pdf", context.cacheDir)
        try {
            file.writeBytes(bytes)
            val descriptor = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
            return android.graphics.pdf.PdfRenderer(descriptor).use { renderer ->
                renderer.pageCount
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun doctorPickerUsesTheExistingDirectoryAndPrefillsTheSelectedDoctor() {
        composeRule.setContent {
            MaterialTheme {
                ForeignPrescriptionEditorScreen(onBack = {})
            }
        }

        composeRule.onNodeWithText("Wybierz lekarza z katalogu").performClick()
        composeRule.onNodeWithText("Dr Gustavo Polacow Korn — São Paulo").performClick()
        composeRule.onAllNodesWithText("Dr Gustavo Polacow Korn").assertCountEquals(2)
    }
}
