// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class PopulationFileImportTest {
    private val raw = """{"data":[],"pagination":{"page":1,"page_size":20,"has_next":false}}"""
    private fun read(text: String) = PopulationFileImport.read { text.byteInputStream() }
    @Test fun validPage() { val result = read(raw); assertEquals(PopulationImportStatus.AVAILABLE, result.status); assertEquals(1, result.page?.page) }
    @Test fun bomAccepted() { assertEquals(PopulationImportStatus.AVAILABLE, read("\uFEFF" + raw).status) }
    @Test fun malformedJson() { assertEquals(PopulationImportStatus.INVALID_DATA, read("{").status) }
    @Test fun malformedUtf8() { assertEquals(PopulationImportStatus.INVALID_DATA, PopulationFileImport.read { byteArrayOf(0xC3.toByte(), 0x28).inputStream() }.status) }
    @Test fun byteLimit() { assertEquals(PopulationImportStatus.TOO_LARGE, read("ą".repeat(250001)).status) }
    @Test fun exactLimitNotOversized() { assertEquals(PopulationImportStatus.INVALID_DATA, read(" ".repeat(500000)).status) }
    @Test fun absentStream() { assertEquals(PopulationImportStatus.READ_ERROR, PopulationFileImport.read { null }.status) }
    @Test fun deniedStream() { assertEquals(PopulationImportStatus.READ_ERROR, PopulationFileImport.read { throw SecurityException("synthetic") }.status) }
    @Test fun ioError() { assertEquals(PopulationImportStatus.READ_ERROR, PopulationFileImport.read { throw IOException("synthetic") }.status) }
    @Test fun closesStream() { var closed = false; val input = object : ByteArrayInputStream(raw.toByteArray()) { override fun close() { closed = true; super.close() } }; PopulationFileImport.read { input }; assertTrue(closed) }
}
