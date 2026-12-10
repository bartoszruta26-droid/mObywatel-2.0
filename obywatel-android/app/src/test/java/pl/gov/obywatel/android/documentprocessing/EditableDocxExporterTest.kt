// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditableDocxExporterTest {
    private val png = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p3sAAAAASUVORK5CYII="
    )

    private fun sample(): EditableDocument = EditableDocument(
        id = "sample",
        title = "Dokument testowy",
        pages = listOf(
            EditablePage(
                number = 1,
                widthPoints = 595f,
                heightPoints = 842f,
                blocks = listOf(
                    TextDocumentBlock(
                        id = "heading",
                        text = "Zażółć gęślą jaźń",
                        role = TextRole.TITLE,
                        bounds = DocumentBounds(0.1f, 0.08f, 0.9f, 0.16f),
                        provenance = BlockProvenance(BlockOrigin.PDF_TEXT_LAYER)
                    ),
                    TableDocumentBlock(
                        id = "table",
                        rows = listOf(
                            listOf(TableCell("Nazwa", isHeader = true), TableCell("Wartość", isHeader = true)),
                            listOf(TableCell("Łącznie"), TableCell("123,45 zł"))
                        )
                    ),
                    ImageDocumentBlock(
                        id = "figure",
                        asset = DocumentImageAsset(
                            id = "image-1",
                            fileName = "wykres.png",
                            contentType = "image/png",
                            bytes = png,
                            pixelWidth = 1,
                            pixelHeight = 1
                        ),
                        bounds = DocumentBounds(0.12f, 0.45f, 0.88f, 0.78f),
                        alternativeText = "Wykres kontrolny"
                    )
                )
            )
        )
    )

    @Test
    fun createsValidOpcPackageWithTablesAndEmbeddedImageRelationships() {
        val bytes = EditableDocxExporter().exportToByteArray(sample(), DocxExportMode.FREE_EDITING)
        val entries = readZip(bytes)

        assertNotNull(entries["[Content_Types].xml"])
        assertNotNull(entries["_rels/.rels"])
        assertNotNull(entries["word/document.xml"])
        assertNotNull(entries["word/_rels/document.xml.rels"])
        assertNotNull(entries["word/styles.xml"])

        val document = entries.getValue("word/document.xml").decodeToString()
        assertTrue(document.contains("<w:tbl>"))
        assertTrue(document.contains("<w:drawing>"))
        assertTrue(document.contains("Zażółć gęślą jaźń"))
        assertTrue(document.contains("123,45 zł"))

        val relationships = entries.getValue("word/_rels/document.xml.rels").decodeToString()
        val mediaEntry = Regex("""Target="media/([^"]+)"""").find(relationships)?.groupValues?.get(1)
        assertNotNull(mediaEntry)
        assertArrayEquals(png, entries["word/media/$mediaEntry"])
        assertTrue(relationships.contains("""Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image""""))

        entries.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.forEach { (_, xml) ->
            val factory = DocumentBuilderFactory.newInstance()
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            factory.newDocumentBuilder().parse(ByteArrayInputStream(xml))
        }
    }

    @Test
    fun padsMissingOcrCellsToKeepTheWordTableGridRectangular() {
        val source = sample()
        val page = source.pages.single()
        val table = TableDocumentBlock(
            id = "uneven-table",
            rows = listOf(
                listOf(TableCell("Pozycja"), TableCell("Kwota")),
                listOf(TableCell("Rabat"))
            )
        )
        val document = source.copy(pages = listOf(page.copy(blocks = listOf(table))))
        val entries = readZip(EditableDocxExporter().exportToByteArray(document, DocxExportMode.FREE_EDITING))
        val xml = entries.getValue("word/document.xml").decodeToString()

        assertTrue(xml.contains("<w:tblGrid><w:gridCol"))
        val rows = Regex("<w:tr>(.*?)</w:tr>").findAll(xml).map { it.groupValues[1] }.toList()
        assertEquals(2, rows.size)
        rows.forEach { row -> assertEquals(2, Regex("<w:tc>").findAll(row).count()) }
        assertTrue("Brakującą komórkę należy wyeksportować jako pustą komórkę Worda.",
            rows.last().contains("<w:tc><w:tcPr></w:tcPr><w:p/></w:tc>"))
    }

    @Test
    fun editorKeepsTextTableAndReadingOrderChangesInModel() {
        val original = sample()
        val edited = EditableDocumentEditor.replaceText(original, "heading", "Poprawiony tekst")
        val tableEdited = EditableDocumentEditor.replaceTable(
            edited,
            "table",
            listOf(listOf(TableCell("Kolumna A", isHeader = true)), listOf(TableCell("Dane")))
        )
        val reordered = EditableDocumentEditor.reorder(
            tableEdited,
            pageNumber = 1,
            orderedBlockIds = listOf("figure", "table", "heading")
        )

        assertEquals("Zażółć gęślą jaźń", (original.pages.single().blocks[0] as TextDocumentBlock).text)
        assertEquals("Poprawiony tekst", (reordered.pages.single().blocks[2] as TextDocumentBlock).text)
        val reorderedTable = reordered.pages.single().blocks[1] as TableDocumentBlock
        assertEquals(2, reorderedTable.rows.size)
        assertEquals(1, reorderedTable.rows.first().size)
        assertEquals("Kolumna A", reorderedTable.rows.first().first().text)
        assertEquals(listOf(0, 1, 2), reordered.pages.single().blocks.map { it.readingOrder })
    }

    @Test
    fun exportModesProduceWordDocumentPackages() {
        val exporter = EditableDocxExporter()
        val faithful = readZip(exporter.exportToByteArray(sample(), DocxExportMode.FAITHFUL_LAYOUT))
        val editable = readZip(exporter.exportToByteArray(sample(), DocxExportMode.FREE_EDITING))
        assertTrue(faithful.getValue("word/document.xml").isNotEmpty())
        assertTrue(editable.getValue("word/document.xml").isNotEmpty())
        val faithfulXml = faithful.getValue("word/document.xml").decodeToString()
        val editableXml = editable.getValue("word/document.xml").decodeToString()
        assertTrue("Wierny układ powinien pozycjonować grafikę względem strony.", faithfulXml.contains("<wp:anchor"))
        assertTrue("Kwadratowy obraz powinien być wyśrodkowany w szerszym prostokącie źródłowym.",
            faithfulXml.contains("<wp:positionH relativeFrom=\"page\"><wp:posOffset>2013839</wp:posOffset>"))
        assertTrue("Tryb swobodny powinien używać przepływu tekstu.", editableXml.contains("<wp:inline"))
        assertTrue("Tryb swobodny nie powinien kotwiczyć grafiki do strony.", !editableXml.contains("<wp:anchor"))
        assertNotEquals(
            faithful.getValue("word/document.xml").decodeToString(),
            editable.getValue("word/document.xml").decodeToString()
        )

        // CI opens this fixture with LibreOffice Writer after validating the OPC ZIP package.
        val fixture = java.io.File("build/outputs/pdf2ocr2doc-test-fixture.docx")
        fixture.parentFile?.mkdirs()
        fixture.writeBytes(exporter.exportToByteArray(sample(), DocxExportMode.FREE_EDITING))
        assertTrue(fixture.isFile && fixture.length() > 0L)
    }

    private fun readZip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        return entries
    }
}
