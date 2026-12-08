// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class NextcloudTablesCodecTest {
    @Test fun ocsTablesAndColumnsDecodeWithStableIds() {
        val tables = NextcloudTablesCodec.tables("""{"ocs":{"meta":{"status":"ok"},"data":[{"id":12,"title":"Zadania","rowsCount":80}]}}""")
        assertEquals(listOf(NextcloudTable(12, "Zadania", 80)), tables)
        val columns = NextcloudTablesCodec.columns("""{"ocs":{"meta":{"status":"ok"},"data":[{"id":9,"title":"Nazwa","type":"text"}]}}""")
        assertEquals(listOf(NextcloudTableColumn(9,"Nazwa","text")), columns)
    }

    @Test fun rowValuesAreMatchedByColumnIdAndNullsStayEmpty() {
        val rows = NextcloudTablesCodec.rows("""[{"id":1,"data":[{"columnId":9,"value":"Przykład"},{"columnId":3,"value":null},{"columnId":6,"value":42}]}]""")
        assertEquals(mapOf(9L to "Przykład", 3L to "", 6L to "42"), rows.single().cells)
    }

    @Test fun unsuccessfulOcsResponseAndOversizedPagesAreRejected() {
        assertTrue(runCatching { NextcloudTablesCodec.tables("""{"ocs":{"meta":{"status":"failure"},"data":[]}}""") }.isFailure)
        val oversized = (1..51).joinToString(",", "[", "]") { """{"id":$it,"data":[]}""" }
        assertTrue(runCatching { NextcloudTablesCodec.rows(oversized) }.isFailure)
    }
    @Test fun writePayloadContainsOnlyExplicitlyChangedSupportedColumns() {
        val cols = listOf(NextcloudTableColumn(9, "Nazwa", "text", "line"),
            NextcloudTableColumn(10, "Wybór", "selection", ""))
        val raw = NextcloudTablesCodec.textChanges(cols, mapOf(9L to "Nowa wartość"))
        val data = org.json.JSONObject(raw).getJSONObject("data")
        assertEquals(1, data.length())
        assertEquals("Nowa wartość", data.getString("9"))
        assertFalse(data.has("10"))
        assertTrue(runCatching { NextcloudTablesCodec.textChanges(cols, mapOf(10L to "1")) }.isFailure)
        assertTrue(runCatching { NextcloudTablesCodec.textChanges(cols, mapOf(999L to "x")) }.isFailure)
        assertTrue(runCatching { NextcloudTablesCodec.textChanges(cols, emptyMap()) }.isFailure)
        assertTrue(runCatching { NextcloudTablesCodec.textChanges(cols, mapOf(9L to "a".repeat(4001))) }.isFailure)
    }

}
