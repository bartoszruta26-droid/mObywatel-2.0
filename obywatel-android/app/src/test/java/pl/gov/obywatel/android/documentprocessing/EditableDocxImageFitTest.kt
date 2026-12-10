// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.documentprocessing

import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

class EditableDocxImageFitTest {
    // The 200 pt source square starts at (100 pt, 100 pt) on a 400 pt page.
    private val bounds = DocumentBounds(0.25f, 0.25f, 0.75f, 0.75f)
    private val square = asset("square", 1, 1,
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p3sAAAAASUVORK5CYII=")
    private val portrait = asset("portrait", 100, 200,
        "iVBORw0KGgoAAAANSUhEUgAAAGQAAADICAIAAACRXtOWAAABJElEQVR42u3QAQ0AAAgDoMewp+WMZ4UHYCMBmT1KUSBLlixZsmQpkCVLlixZshTIkiVLlixZCmTJkiVLliwFsmTJkiVLlgJZsmTJkiVLgSxZsmTJkqVAlixZsmTJUiBLlixZsmQpkCVLlixZshTIkiVLlixZCmTJkiVLliwFsmTJkiVLlgJZsmTJkiVLgSxZsmTJkqVAlixZsmTJUiBLlixZsmQpkCVLlixZshTIkiVLlixZCmTJkiVLliwFsmTJkiVLlgJZsmTJkiVLgSxZsmTJkqVAlixZsmTJUiBLlixZsmQpkCVLlixZshTIkiVLlixZCmTJkiVLliwFsmTJkiVLlgJZsmTJkiVLgSxZsmTJkqVAlixZsmTJUiBLlixZsmQp6D3T35gf4WbLHAAAAABJRU5ErkJggg==")
    private val landscape = asset("landscape", 200, 100,
        "iVBORw0KGgoAAAANSUhEUgAAAMgAAABkCAIAAABM5OhcAAAAzElEQVR42u3SMQ0AAAgEsZeBT8whDxMMDE2q4HKpHjgXCTAWxsJYYCyMhbHAWBgLY4GxMBbGAmNhLIwFxsJYGAuMhbEwFhgLY2EsMBbGwlhgLIyFscBYGAtjgbEwFsYCY2EsjAXGwlgYC4yFsTAWGAtjYSwwFsbCWGAsjIWxwFgYC2OBsTAWxgJjYSyMBcbCWBgLjIWxMBYYC2NhLDAWxsJYYCyMhbHAWBgLY4GxMBbGAmNhLIyFsVTAWBgLY4GxMBbGAmNhLIwFxuK3BRvsmB8hwK3mAAAAAElFTkSuQmCC")
    private val fractionalAspect = asset("fractional", 100, 201,
        "iVBORw0KGgoAAAANSUhEUgAAAGQAAADJCAIAAABaAgAzAAABJ0lEQVR42u3QMQ0AAAgDsMnAJ+aQhwUeviZV0FQPR1EgS5YsWbJkKZAlS5YsWbIUyJIlS5YsWQpkyZIlS5YsBbJkyZIlS5YCWbJkyZIlS4EsWbJkyZKlQJYsWbJkyVIgS5YsWbJkKZAlS5YsWbIUyJIlS5YsWQpkyZIlS5YsBbJkyZIlS5YCWbJkyZIlS4EsWbJkyZKlQJYsWbJkyVIgS5YsWbJkKZAlS5YsWbIUyJIlS5YsWQpkyZIlS5YsBbJkyZIlS5YCWbJkyZIlS4EsWbJkyZKlQJYsWbJkyVIgS5YsWbJkKZAlS5YsWbIUyJIlS5YsWQpkyZIlS5YsBbJkyZIlS5YCWbJkyZIlS4EsWbJkyZKlQJYsWbJkyVIgS5YsWbJkKZD1YgGtgxZaDpn+JQAAAABJRU5ErkJggg==")

    @Test
    fun portraitReplacementUsesFullBoxHeightAndCentersHorizontally() {
        val xml = exportReplacement(portrait, DocxExportMode.FAITHFUL_LAYOUT)
        assertEquals(Geometry(1_270_000L, 2_540_000L, 1_905_000L, 1_270_000L), geometry(xml))
        assertEquals(1, xml.getElementsByTagNameNS(WP, "anchor").length)
    }

    @Test
    fun landscapeReplacementUsesFullBoxWidthAndCentersVertically() {
        val xml = exportReplacement(landscape, DocxExportMode.FAITHFUL_LAYOUT)
        assertEquals(Geometry(2_540_000L, 1_270_000L, 1_270_000L, 1_905_000L), geometry(xml))
        assertEquals(1, xml.getElementsByTagNameNS(WP, "anchor").length)
    }

    @Test
    fun matchingAspectRatioFillsTheSourceRectangleWithoutMovingIt() {
        val xml = exportReplacement(square, DocxExportMode.FAITHFUL_LAYOUT)
        assertEquals(Geometry(2_540_000L, 2_540_000L, 1_270_000L, 1_270_000L), geometry(xml))
    }

    @Test
    fun freeEditingKeepsItsInlineWidthAndFractionalAspectDespiteSourceBounds() {
        val xml = exportReplacement(fractionalAspect, DocxExportMode.FREE_EDITING)
        assertEquals(Geometry(5_303_520L, 10_660_075L, null, null), geometry(xml))
        assertEquals(1, xml.getElementsByTagNameNS(WP, "inline").length)
        assertEquals(0, xml.getElementsByTagNameNS(WP, "anchor").length)
    }

    private fun exportReplacement(replacement: DocumentImageAsset, mode: DocxExportMode): Document {
        val original = EditableDocument("image-fit", "Dopasowanie obrazu", listOf(
            EditablePage(1, 400f, 400f, listOf(ImageDocumentBlock("image", square, bounds)))
        ))
        val edited = EditableDocumentEditor.replaceImage(original, "image", replacement)
        assertEquals(bounds, edited.pages.single().blocks.single().bounds)
        val exported = EditableDocxExporter().exportToByteArray(edited, mode)
        val documentXml = ZipInputStream(ByteArrayInputStream(exported)).use { zip ->
            var bytes: ByteArray? = null
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "word/document.xml") bytes = zip.readBytes()
                zip.closeEntry()
            }
            checkNotNull(bytes)
        }
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(documentXml))
    }

    private data class Geometry(val cx: Long, val cy: Long, val x: Long?, val y: Long?)

    private fun geometry(xml: Document): Geometry {
        fun single(namespace: String, name: String): Element {
            val elements = xml.getElementsByTagNameNS(namespace, name)
            assertEquals("Expected one $name element", 1, elements.length)
            return elements.item(0) as Element
        }
        fun offset(name: String): Long? {
            val positions = xml.getElementsByTagNameNS(WP, name)
            if (positions.length == 0) return null
            assertEquals(1, positions.length)
            val position = positions.item(0) as Element
            assertEquals("page", position.getAttribute("relativeFrom"))
            return position.getElementsByTagNameNS(WP, "posOffset").item(0).textContent.toLong()
        }
        val drawing = single(WP, "extent")
        val picture = single(A, "ext")
        val cx = drawing.getAttribute("cx").toLong()
        val cy = drawing.getAttribute("cy").toLong()
        assertEquals(cx, picture.getAttribute("cx").toLong())
        assertEquals(cy, picture.getAttribute("cy").toLong())
        return Geometry(cx, cy, offset("positionH"), offset("positionV"))
    }

    private fun asset(id: String, width: Int, height: Int, png: String) = DocumentImageAsset(
        id, "$id.png", "image/png", Base64.getDecoder().decode(png), width, height
    )

    private companion object {
        const val WP = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
        const val A = "http://schemas.openxmlformats.org/drawingml/2006/main"
    }
}
