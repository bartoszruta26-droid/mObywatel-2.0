// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NextcloudTableFieldTest {
    private val number = NextcloudTableColumn(1, "Kwota", "number")
    private val date = NextcloudTableColumn(2, "Data", "datetime", "date")
    private val time = NextcloudTableColumn(3, "Godzina", "datetime", "time")
    private val check = NextcloudTableColumn(4, "Gotowe", "selection", "check")
    private val datetime = NextcloudTableColumn(5, "Termin", "datetime")

    @Test fun typedPayloadRetainsZeroAndFalse() {
        val columns = listOf(number, date, time, check, datetime)
        val data = JSONObject(NextcloudTablesCodec.textChanges(columns,
            mapOf(1L to "0", 2L to "2028-02-29", 3L to "23:59", 4L to "false",
                5L to "2026-12-08 12:30"))).getJSONObject("data")
        assertTrue(data.get("1") is Number)
        assertEquals(0.0, data.getDouble("1"), 0.0)
        assertEquals("2028-02-29", data.getString("2"))
        assertEquals("23:59", data.getString("3"))
        assertEquals(false, data.get("4"))
        assertEquals("2026-12-08 12:30", data.getString("5"))
    }

    @Test fun decimalCommaAndInvalidInputs() {
        assertEquals(java.math.BigDecimal("12.34"), number.encodeInput("12,34"))
        assertEquals("", number.encodeInput(""))
        listOf("NaN", "1e9", "1.2.3", "1234567890123456").forEach {
            assertTrue(runCatching { number.encodeInput(it) }.isFailure)
        }
        assertTrue(runCatching { date.encodeInput("2026-02-29") }.isFailure)
        assertTrue(runCatching { time.encodeInput("24:00") }.isFailure)
        assertTrue(runCatching { datetime.encodeInput("2026-12-08 99:00") }.isFailure)
        assertTrue(runCatching { check.encodeInput("nieznany") }.isFailure)
        assertFalse(NextcloudTableColumn(7, "Użytkownik", "usergroup").supportsNativeEdit)
        assertFalse(NextcloudTableColumn(8, "Wybór", "selection").supportsNativeEdit)
    }
    @Test fun selectionOptionsUseIdsAndRejectUnknownValues() {
        val options = listOf(NextcloudSelectionOption(0, "A"), NextcloudSelectionOption(7, "B"))
        val single = NextcloudTableColumn(11, "Stan", "selection", options = options)
        val multi = NextcloudTableColumn(12, "Kategorie", "selection", "selection-multi", options)
        val data = JSONObject(NextcloudTablesCodec.textChanges(listOf(single, multi),
            mapOf(11L to "0", 12L to "[7,0]"))).getJSONObject("data")
        assertEquals(0L, data.getLong("11"))
        assertEquals(0L, data.getJSONArray("12").getLong(0))
        assertEquals(7L, data.getJSONArray("12").getLong(1))
        assertEquals("B, A", multi.displayValue("[7,0]"))
        assertEquals(JSONObject.NULL, single.encodeInput(""))
        assertEquals(0, (multi.encodeInput("[]") as org.json.JSONArray).length())
        assertTrue(runCatching { single.encodeInput("99") }.isFailure)
        assertTrue(runCatching { multi.encodeInput("[0,0]") }.isFailure)
        assertTrue(runCatching { multi.encodeInput("[99]") }.isFailure)
    }

    @Test fun columnMetadataLoadsChoiceIdsAndLabels() {
        val column = NextcloudTablesCodec.columns("""[{"id":11,"title":"Stan","type":"selection","subtype":"","selectionOptions":[{"id":0,"label":"A"},{"id":7,"label":"B"}]}]""").single()
        assertTrue(column.isSingleChoice)
        assertEquals("B", column.displayValue("7"))
    }

}
