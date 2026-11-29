// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OcrTableReconstructorTest {
    @Test
    fun detectsAlignedRowsWithoutInventingHeaderSemantics() {
        val lines = listOf(
            OcrLine("Rok", bounds = TextBounds(10f, 10f, 40f, 20f)),
            OcrLine("Wartość", bounds = TextBounds(100f, 10f, 160f, 20f)),
            OcrLine("2025", bounds = TextBounds(11f, 30f, 42f, 40f)),
            OcrLine("123,45 zł", bounds = TextBounds(101f, 30f, 170f, 40f)),
            OcrLine("2026", bounds = TextBounds(12f, 50f, 43f, 60f)),
            OcrLine("150,00 zł", bounds = TextBounds(102f, 50f, 171f, 60f))
        )

        val candidate = OcrTableReconstructor.detect(lines)

        assertNotNull(candidate)
        assertEquals(3, candidate!!.rows.size)
        assertEquals("Rok", candidate.rows[0][0].text)
        assertEquals("Wartość", candidate.rows[0][1].text)
        assertEquals("2025", candidate.rows[1][0].text)
        assertEquals("123,45 zł", candidate.rows[1][1].text)
        assertEquals(6, candidate.sourceLines.size)
        assertFalse("OCR nie dostarcza semantyki nagłówka; nie należy jej zgadywać.",
            candidate.rows.flatten().any { it.isHeader })
    }

    @Test
    fun preservesCompactSingleCellRowsAndKeepsRectangularShape() {
        val lines = listOf(
            OcrLine("Pozycja", bounds = TextBounds(10f, 10f, 55f, 20f)),
            OcrLine("Kwota", bounds = TextBounds(100f, 10f, 145f, 20f)),
            OcrLine("Usługa A", bounds = TextBounds(11f, 30f, 65f, 40f)),
            OcrLine("100 zł", bounds = TextBounds(101f, 30f, 140f, 40f)),
            OcrLine("Rabat", bounds = TextBounds(11f, 40f, 48f, 50f)),
            OcrLine("Usługa B", bounds = TextBounds(12f, 50f, 66f, 60f)),
            OcrLine("200 zł", bounds = TextBounds(102f, 50f, 141f, 60f))
        )

        val candidate = OcrTableReconstructor.detect(lines)

        assertNotNull(candidate)
        val rows = candidate!!.rows
        assertEquals(4, rows.size)
        assertEquals(listOf("Pozycja", "Usługa A", "Rabat", "Usługa B"), rows.map { it[0].text })
        assertEquals(listOf("Kwota", "100 zł", "", "200 zł"), rows.map { it[1].text })
        assertTrueAllRowsHaveTwoColumns(rows)
        assertEquals(7, candidate.sourceLines.size)
    }

    @Test
    fun doesNotAbsorbWideParagraphBetweenTableRows() {
        val lines = listOf(
            OcrLine("Rok", bounds = TextBounds(10f, 10f, 40f, 20f)),
            OcrLine("Wartość", bounds = TextBounds(100f, 10f, 160f, 20f)),
            OcrLine("2025", bounds = TextBounds(11f, 30f, 42f, 40f)),
            OcrLine("123 zł", bounds = TextBounds(101f, 30f, 150f, 40f)),
            OcrLine("Ten akapit opisuje warunki rozliczenia i nie jest wierszem tabeli.",
                bounds = TextBounds(10f, 40f, 240f, 50f)),
            OcrLine("2026", bounds = TextBounds(12f, 50f, 43f, 60f)),
            OcrLine("150 zł", bounds = TextBounds(102f, 50f, 151f, 60f))
        )

        val candidate = OcrTableReconstructor.detect(lines)

        assertNotNull(candidate)
        assertEquals(3, candidate!!.rows.size)
        assertEquals(6, candidate.sourceLines.size)
        assertFalse(candidate.sourceLines.any { it.text.startsWith("Ten akapit") })
    }

    @Test
    fun doesNotConvertOrdinaryParagraphLinesIntoTable() {
        val lines = listOf(
            OcrLine("Pierwszy wiersz akapitu", bounds = TextBounds(10f, 10f, 180f, 20f)),
            OcrLine("Drugi wiersz akapitu", bounds = TextBounds(10f, 30f, 175f, 40f)),
            OcrLine("Trzeci wiersz akapitu", bounds = TextBounds(10f, 50f, 170f, 60f))
        )
        assertNull(OcrTableReconstructor.detect(lines))
    }

    private fun assertTrueAllRowsHaveTwoColumns(rows: List<List<TableCell>>) {
        rows.forEach { assertEquals(2, it.size) }
    }
}
