// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OcrTableReconstructorTest {
    @Test
    fun detectsAlignedRowsAndBuildsEditableWordCells() {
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
        assertEquals(true, candidate.rows.first().all { it.isHeader })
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
}
