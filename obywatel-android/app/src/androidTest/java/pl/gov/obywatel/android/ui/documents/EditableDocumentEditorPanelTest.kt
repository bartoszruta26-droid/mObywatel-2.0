// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ui.documents

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.gov.obywatel.android.documentprocessing.BlockOrigin
import pl.gov.obywatel.android.documentprocessing.BlockReviewState
import pl.gov.obywatel.android.documentprocessing.DocxExportMode
import pl.gov.obywatel.android.documentprocessing.EditableDocument
import pl.gov.obywatel.android.documentprocessing.EditablePage
import pl.gov.obywatel.android.documentprocessing.TextDocumentBlock
import pl.gov.obywatel.android.documentprocessing.TableDocumentBlock
import pl.gov.obywatel.android.documentprocessing.TableCell
import pl.gov.obywatel.android.documentprocessing.ImageDocumentBlock
import pl.gov.obywatel.android.documentprocessing.DocumentImageAsset
import pl.gov.obywatel.android.ui.theme.ObywatelTheme

class EditableDocumentEditorPanelTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val source = EditableDocument(
        id = "editor-regression-fixture",
        title = "Dokument testowy",
        pages = listOf(EditablePage(1, 595f, 842f, listOf(TextDocumentBlock("text-1", "Pierwotny odczyt"))))
    )

    @Test
    fun editorSectionsStartCollapsedAndCanBeToggledIndependently() {
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(source, {}, { _, _ -> }, {})
            }
        }
        composeRule.onNodeWithText("Pierwotny odczyt").assertDoesNotExist()
        composeRule.onNodeWithText("OCR").performScrollTo().performClick()
        composeRule.onNodeWithText("Dokument źródłowy: 1 stron.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Podgląd").performScrollTo().performClick()
        composeRule.onNodeWithText("Pierwotny odczyt").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("OCR").performScrollTo().performClick()
        composeRule.onNodeWithText("Dokument źródłowy: 1 stron.", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Pierwotny odczyt").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun expandedSectionSurvivesSavedStateRestoration() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            ObywatelTheme {
                DocumentEditorSection("Sekcja testowa") { Text("Treść sekcji testowej") }
            }
        }
        composeRule.onNodeWithText("Sekcja testowa").performClick()
        composeRule.onNodeWithText("Treść sekcji testowej").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Treść sekcji testowej").assertIsDisplayed()
    }

    @Test
    fun correctedOcrTextReachesPreviewAndExportWithoutChangingSource() {
        var changed: EditableDocument? = null
        var exported: Pair<EditableDocument, DocxExportMode>? = null
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(source, { changed = it },
                    { document, mode -> exported = document to mode }, {})
            }
        }
        composeRule.onNodeWithText("Wprowadzanie danych").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("Poprawiony tekst")
        composeRule.onNodeWithText("Wprowadzanie danych").performScrollTo().performClick()
        composeRule.onNodeWithText("Podgląd").performScrollTo().performClick()
        composeRule.onNodeWithText("Poprawiony tekst").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Eksport").performScrollTo().performClick()
        composeRule.onNodeWithText("Eksportuj — swobodna edycja").performScrollTo().performClick()
        composeRule.runOnIdle {
            val corrected = changed!!.pages.single().blocks.single() as TextDocumentBlock
            assertEquals("Poprawiony tekst", corrected.text)
            assertEquals(BlockOrigin.OCR, corrected.provenance.origin)
            assertEquals(BlockReviewState.CORRECTED, corrected.provenance.reviewState)
            assertEquals("Pierwotny odczyt", corrected.provenance.originalText)
            assertEquals("Pierwotny odczyt", (source.pages.single().blocks.single() as TextDocumentBlock).text)
            assertEquals(changed, exported!!.first)
            assertEquals(DocxExportMode.FREE_EDITING, exported!!.second)
        }
    }

    @Test
    fun exportButtonsSendDistinctModesToHost() {
        val modes = mutableListOf<DocxExportMode>()
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(source, {}, { _, mode -> modes.add(mode) }, {})
            }
        }
        composeRule.onNodeWithText("Eksport").performScrollTo().performClick()
        composeRule.onNodeWithText("Eksportuj — wierny układ PDF").performScrollTo().performClick()
        composeRule.onNodeWithText("Eksportuj — swobodna edycja").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(DocxExportMode.FAITHFUL_LAYOUT, DocxExportMode.FREE_EDITING), modes)
        }
    }

    @Test
    fun tableCorrectionUpdatesPreviewAndPreservesOriginalCellText() {
        val table = TableDocumentBlock("table-1", listOf(listOf(TableCell("Pierwotna komórka"))))
        val fixture = source.copy(pages = listOf(source.pages.single().copy(blocks = listOf(table))))
        var changed: EditableDocument? = null
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(fixture, { changed = it }, { _, _ -> }, {})
            }
        }
        composeRule.onNodeWithText("Wprowadzanie danych").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("Zmieniona komórka")
        composeRule.onNodeWithText("Wprowadzanie danych").performScrollTo().performClick()
        composeRule.onNodeWithText("Podgląd").performScrollTo().performClick()
        composeRule.onNodeWithText("Zmieniona komórka").performScrollTo().assertIsDisplayed()
        composeRule.runOnIdle {
            val actual = changed!!.pages.single().blocks.single() as TableDocumentBlock
            assertEquals("Zmieniona komórka", actual.rows.single().single().text)
            assertEquals("Pierwotna komórka", actual.provenance.originalText)
            assertEquals("Pierwotna komórka", table.rows.single().single().text)
        }
    }

    @Test
    fun movingBlockDownUpdatesReadingOrderInHostDocument() {
        val first = TextDocumentBlock("first", "Pierwszy tekst", readingOrder = 0)
        val second = TextDocumentBlock("second", "Drugi tekst", readingOrder = 1)
        var current by mutableStateOf(source.copy(pages = listOf(source.pages.single().copy(
            blocks = listOf(first, second)
        ))))
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(current, { current = it }, { _, _ -> }, {})
            }
        }
        composeRule.onNodeWithText("Wprowadzanie danych").performScrollTo().performClick()
        composeRule.onAllNodesWithText("↓")[0].performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("second", "first"), current.pages.single().blocks.map { it.id })
            assertEquals(listOf(0, 1), current.pages.single().blocks.map { it.readingOrder })
        }
    }

    @Test
    fun replacingImageRequestsOnlyTheSelectedBlockFromHost() {
        val image = ImageDocumentBlock(
            "image-1", DocumentImageAsset("asset-1", "fixture.png", "image/png", byteArrayOf(1))
        )
        val fixture = source.copy(pages = listOf(source.pages.single().copy(blocks = listOf(image))))
        val requests = mutableListOf<String>()
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(fixture, {}, { _, _ -> }, { requests.add(it) })
            }
        }
        composeRule.onNodeWithText("Wprowadzanie danych").performScrollTo().performClick()
        composeRule.onNodeWithText("Zastąp obraz").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(listOf("image-1"), requests) }
    }

    @Test
    fun ocrReviewCanApproveAndFlagRecognizedTextWithoutEditingSource() {
        var changed: EditableDocument? = null
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(source, { changed = it }, { _, _ -> }, {})
            }
        }
        composeRule.onNodeWithText("OCR").performScrollTo().performClick()
        composeRule.onNodeWithText("Odczyt: Pierwotny odczyt").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Oznacz jako sprawdzony").performScrollTo().performClick()
        composeRule.onNodeWithText("Status: sprawdzony").performScrollTo().assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(BlockReviewState.APPROVED, changed!!.pages.single().blocks.single().provenance.reviewState)
        }
        composeRule.onNodeWithText("Wymaga sprawdzenia").performScrollTo().performClick()
        composeRule.onNodeWithText("Status: wymaga sprawdzenia").performScrollTo().assertIsDisplayed()
        composeRule.runOnIdle {
            val block = changed!!.pages.single().blocks.single() as TextDocumentBlock
            assertEquals(BlockReviewState.NEEDS_REVIEW, block.provenance.reviewState)
            assertEquals("Pierwotny odczyt", block.text)
            assertEquals(BlockReviewState.UNREVIEWED, source.pages.single().blocks.single().provenance.reviewState)
        }
    }

    @Test
    fun blockReorderReachesExportWithoutWaitingForHostToRecompose() {
        val fixture = source.copy(pages = listOf(source.pages.single().copy(blocks = listOf(
            TextDocumentBlock("first", "Pierwszy tekst", readingOrder = 0),
            TextDocumentBlock("second", "Drugi tekst", readingOrder = 1)
        ))))
        var changed: EditableDocument? = null
        var exported: EditableDocument? = null
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(fixture, { changed = it }, { document, _ -> exported = document }, {})
            }
        }
        composeRule.onNodeWithText("Wprowadzanie danych").performScrollTo().performClick()
        composeRule.onAllNodesWithText("↓")[0].performScrollTo().performClick()
        composeRule.onNodeWithText("Wprowadzanie danych").performScrollTo().performClick()
        composeRule.onNodeWithText("Eksport").performScrollTo().performClick()
        composeRule.onNodeWithText("Eksportuj — swobodna edycja").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("second", "first"), changed!!.pages.single().blocks.map { it.id })
            assertEquals(changed, exported)
            assertEquals(listOf("first", "second"), fixture.pages.single().blocks.map { it.id })
        }
    }

    @Test
    fun editorSectionAnnouncesCollapsedAndExpandedState() {
        composeRule.setContent {
            ObywatelTheme {
                DocumentEditorSection("Sekcja testowa") { Text("Treść testowa") }
            }
        }
        val header = composeRule.onNodeWithText("Sekcja testowa")
        header.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Zwinięta"))
        header.performClick()
        header.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Rozwinięta"))
        composeRule.onNodeWithText("Treść testowa").assertIsDisplayed()
        header.performClick()
        header.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Zwinięta"))
        composeRule.onNodeWithText("Treść testowa").assertDoesNotExist()
    }
}
