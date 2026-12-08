// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class LegalPdfExporterTest {
    @Test fun rendersSingleAndMultipleA4Pages() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("legal-export-", ".pdf", context.cacheDir)
        try {
            file.outputStream().use { LegalPdfExporter.write("Informacje prawne", "Zażółć gęślą jaźń.", it) }
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                assertEquals(1, renderer.pageCount)
                renderer.openPage(0).use { page ->
                    assertEquals(595, page.width)
                    assertEquals(842, page.height)
                }
            }
            file.outputStream().use {
                LegalPdfExporter.write("Opracowanie", (1..300).joinToString("\n") { n ->
                    "Rozdział $n — polskie znaki: ąęćłńóśźż. https://example.org/" + "x".repeat(140)
                }, it)
            }
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                assertTrue(renderer.pageCount > 1)
                renderer.openPage(renderer.pageCount - 1).use { page -> assertEquals(842, page.height) }
            }
        } finally { file.delete() }
    }
}
