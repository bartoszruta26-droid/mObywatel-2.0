// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ui.documents

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
}
