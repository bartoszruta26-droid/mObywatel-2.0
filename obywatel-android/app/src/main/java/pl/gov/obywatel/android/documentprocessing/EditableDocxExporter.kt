// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class DocxExportMode {
    /** Zachowuje kolejność, przybliżone położenie i rozmiary bloków źródłowych. */
    FAITHFUL_LAYOUT,
    /** Priorytetem jest edytowalny tekst, tabele i obrazy w naturalnym przepływie. */
    FREE_EDITING
}

/**
 * Minimalny generator OOXML bez zależności od serwera ani bibliotek Office.
 * Tworzy prawdziwe tabele Worda oraz osadzone obrazy z relacjami OPC.
 */
class EditableDocxExporter {
    fun export(document: EditableDocument, mode: DocxExportMode, output: OutputStream) {
        val images = document.pages.flatMap { it.blocks }.filterIsInstance<ImageDocumentBlock>()
            .distinctBy { it.asset.id }
        val imageRelationships = images.mapIndexed { index, block ->
            block.asset.id to "rIdImage${index + 1}"
        }.toMap()
        val xml = documentXml(document, mode, imageRelationships)
        ZipOutputStream(output).use { zip ->
            zip.putText("[Content_Types].xml", contentTypes(images))
            zip.putText("_rels/.rels", rootRelationships())
            zip.putText("word/document.xml", xml)
            zip.putText("word/_rels/document.xml.rels", documentRelationships(images, imageRelationships))
            zip.putText("word/styles.xml", stylesXml())
            images.forEach { block ->
                val safeName = safeImageName(block.asset)
                zip.putBytes("word/media/$safeName", block.asset.bytes)
            }
            zip.finish()
        }
    }

    fun exportToByteArray(document: EditableDocument, mode: DocxExportMode): ByteArray {
        val output = ByteArrayOutputStream()
        export(document, mode, output)
        return output.toByteArray()
    }

    private fun documentXml(
        document: EditableDocument,
        mode: DocxExportMode,
        relationships: Map<String, String>
    ): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"><w:body>""")
        document.pages.forEachIndexed { pageIndex, page ->
            val ordered = page.blocks.sortedBy { it.readingOrder }
            ordered.forEach { block ->
                when (block) {
                    is TextDocumentBlock -> append(textParagraph(block, mode))
                    is TableDocumentBlock -> append(tableXml(block))
                    is ImageDocumentBlock -> append(imageParagraph(block, mode, relationships[block.asset.id]!!, page))
                }
            }
            if (pageIndex < document.pages.lastIndex) append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
        }
        val firstPage = document.pages.first()
        val pageWidthTwips = (firstPage.widthPoints * 20f).toInt().coerceAtLeast(1)
        val pageHeightTwips = (firstPage.heightPoints * 20f).toInt().coerceAtLeast(1)
        append("""<w:sectPr><w:pgSz w:w="$pageWidthTwips" w:h="$pageHeightTwips"/><w:pgMar w:top="720" w:right="720" w:bottom="720" w:left="720" w:header="360" w:footer="360" w:gutter="0"/></w:sectPr></w:body></w:document>""")
    }

    private fun textParagraph(block: TextDocumentBlock, mode: DocxExportMode): String {
        val style = when (block.role) {
            TextRole.TITLE -> "Title"
            TextRole.HEADING_1 -> "Heading1"
            TextRole.HEADING_2 -> "Heading2"
            else -> "Normal"
        }
        val position = if (mode == DocxExportMode.FAITHFUL_LAYOUT && block.bounds != null) {
            val left = (block.bounds.left * 9000).toInt().coerceAtLeast(0)
            val right = ((1f - block.bounds.right) * 9000).toInt().coerceAtLeast(0)
            val before = (block.bounds.top * 9000).toInt().coerceAtLeast(0)
            """<w:ind w:left="$left" w:right="$right"/><w:spacing w:before="$before" w:after="0"/>"""
        } else ""
        val runProperties = buildString {
            if (block.bold) append("<w:b/>")
            if (block.italic) append("<w:i/>")
        }.let { if (it.isEmpty()) "" else "<w:rPr>$it</w:rPr>" }
        return """<w:p><w:pPr><w:pStyle w:val="$style"/>$position</w:pPr><w:r>$runProperties<w:t xml:space="preserve">${escapeXml(block.text)}</w:t></w:r></w:p>"""
    }

    private fun tableXml(block: TableDocumentBlock): String = buildString {
        val columnCount = block.rows.maxOf { row -> row.sumOf { it.columnSpan } }
        val columnWidth = (9000 / columnCount).coerceAtLeast(1)
        append("""<w:tbl><w:tblPr><w:tblW w:w="5000" w:type="pct"/><w:tblBorders><w:top w:val="single" w:sz="4" w:color="808080"/><w:left w:val="single" w:sz="4" w:color="808080"/><w:bottom w:val="single" w:sz="4" w:color="808080"/><w:right w:val="single" w:sz="4" w:color="808080"/><w:insideH w:val="single" w:sz="4" w:color="B0B0B0"/><w:insideV w:val="single" w:sz="4" w:color="B0B0B0"/></w:tblBorders></w:tblPr>""")
        append("<w:tblGrid>")
        repeat(columnCount) { append("""<w:gridCol w:w="$columnWidth"/>""") }
        append("</w:tblGrid>")
        block.rows.forEach { row ->
            append("<w:tr>")
            var occupiedColumns = 0
            row.forEach { cell ->
                val span = if (cell.columnSpan > 1) """<w:gridSpan w:val="${cell.columnSpan}"/>""" else ""
                val shading = if (cell.isHeader) """<w:shd w:fill="E7EDF5"/>""" else ""
                val bold = if (cell.isHeader) "<w:b/>" else ""
                append("""<w:tc><w:tcPr>$span$shading</w:tcPr><w:p><w:r><w:rPr>$bold</w:rPr><w:t xml:space="preserve">${escapeXml(cell.text)}</w:t></w:r></w:p></w:tc>""")
                occupiedColumns += cell.columnSpan
            }
            // OCR may miss a cell. Emit an explicit empty Word cell rather than
            // shifting all following rows into a different column structure.
            repeat((columnCount - occupiedColumns).coerceAtLeast(0)) {
                append("<w:tc><w:tcPr></w:tcPr><w:p/></w:tc>")
            }
            append("</w:tr>")
        }
        append("</w:tbl>")
    }

    private fun imageParagraph(
        block: ImageDocumentBlock,
        mode: DocxExportMode,
        relationshipId: String,
        page: EditablePage
    ): String {
        val bounds = block.bounds
        val faithful = mode == DocxExportMode.FAITHFUL_LAYOUT && bounds != null
        val aspect = block.asset.pixelHeight.toDouble() / block.asset.pixelWidth.toDouble()
        val pageWidthEmu = (page.widthPoints * 12700.0).toLong().coerceAtLeast(1L)
        val pageHeightEmu = (page.heightPoints * 12700.0).toLong().coerceAtLeast(1L)
        val boxWidthEmu = if (faithful) (bounds!!.width * pageWidthEmu).toLong() else (5.8 * 914400).toLong()
        val boxHeightEmu = if (faithful) (bounds!!.height * pageHeightEmu).toLong() else (boxWidthEmu * aspect).toLong()
        // Fit the image inside the source rectangle without distorting its aspect ratio.
        val scale = minOf(1.0, boxWidthEmu.toDouble() / (boxHeightEmu / aspect).coerceAtLeast(1.0))
        val cx = (boxWidthEmu * scale).toLong().coerceAtLeast(1L)
        val cy = (cx * aspect).toLong().coerceAtLeast(1L)
        val x = if (faithful) (bounds!!.left * pageWidthEmu).toLong() + (boxWidthEmu - cx) / 2L else 0L
        val y = if (faithful) (bounds!!.top * pageHeightEmu).toLong() + (boxHeightEmu - cy) / 2L else 0L
        val description = escapeXml(block.alternativeText.ifBlank { block.asset.fileName })
        val docPrId = relationshipId.removePrefix("rIdImage").toIntOrNull() ?: 1
        val drawingPosition = if (faithful) {
            """<wp:anchor distT="0" distB="0" distL="0" distR="0" simplePos="0" relativeHeight="0" behindDoc="1" locked="0" layoutInCell="1" allowOverlap="1"><wp:simplePos x="0" y="0"/><wp:positionH relativeFrom="page"><wp:posOffset>$x</wp:posOffset></wp:positionH><wp:positionV relativeFrom="page"><wp:posOffset>$y</wp:posOffset></wp:positionV><wp:extent cx="$cx" cy="$cy"/><wp:effectExtent l="0" t="0" r="0" b="0"/><wp:wrapNone/><wp:docPr id="$docPrId" name="$description" descr="$description"/><wp:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect="1"/></wp:cNvGraphicFramePr>"""
        } else {
            """<wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="$cx" cy="$cy"/><wp:docPr id="$docPrId" name="$description" descr="$description"/><wp:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect="1"/></wp:cNvGraphicFramePr>"""
        }
        val drawingEnd = if (faithful) "</wp:anchor>" else "</wp:inline>"
        return """<w:p><w:r><w:drawing>$drawingPosition<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic><pic:nvPicPr><pic:cNvPr id="$docPrId" name="$description"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="$relationshipId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic>$drawingEnd</w:drawing></w:r></w:p>"""
    }

    private fun contentTypes(images: List<ImageDocumentBlock>): String {
        val defaults = images.map { it.asset.contentType to extension(it.asset.contentType) }.distinctBy { it.second }
            .joinToString("") { (type, ext) -> """<Default Extension="$ext" ContentType="$type"/>""" }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>$defaults<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/></Types>"""
    }

    private fun rootRelationships() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>"""

    private fun documentRelationships(
        images: List<ImageDocumentBlock>,
        ids: Map<String, String>
    ): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        images.forEach { block ->
            append("""<Relationship Id="${ids.getValue(block.asset.id)}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/${safeImageName(block.asset)}"/>""")
        }
        append("</Relationships>")
    }

    private fun stylesXml() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style><w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:basedOn w:val="Normal"/><w:rPr><w:b/><w:sz w:val="32"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:rPr><w:b/><w:sz w:val="28"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:rPr><w:b/><w:sz w:val="24"/></w:rPr></w:style></w:styles>"""

    private fun safeImageName(asset: DocumentImageAsset): String {
        val ext = extension(asset.contentType)
        val base = asset.fileName.substringBeforeLast('.', asset.fileName)
            .replace(Regex("[^A-Za-z0-9_-]"), "_").take(48).ifBlank { asset.id.take(12) }
        val suffix = asset.id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(16)
        return "${base}_${suffix}.$ext"
    }

    private fun extension(contentType: String): String = when (contentType) {
        "image/png" -> "png"
        "image/jpeg" -> "jpg"
        "image/gif" -> "gif"
        else -> error("Nieobsługiwany typ obrazu: $contentType")
    }

    private fun escapeXml(value: String): String = buildString(value.length) {
        value.forEach { char ->
            when (char) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (char == '\t' || char == '\n' || char == '\r' || char.code >= 0x20) append(char)
            }
        }
    }

    private fun ZipOutputStream.putText(name: String, value: String) =
        putBytes(name, value.toByteArray(Charsets.UTF_8))

    private fun ZipOutputStream.putBytes(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }
}
