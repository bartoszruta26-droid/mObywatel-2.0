// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ui.documents

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.gov.obywatel.android.documentprocessing.EditableDocument
import pl.gov.obywatel.android.documentprocessing.EditablePage
import pl.gov.obywatel.android.documentprocessing.TextDocumentBlock
import pl.gov.obywatel.android.ui.theme.ObywatelTheme

class EditableDocumentReorderExportTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun reorderReachesExportBeforeHostRecomposes() {
        val fixture = EditableDocument("reorder-fixture", "Dokument testowy", listOf(
            EditablePage(1, 595f, 842f, listOf(
                TextDocumentBlock("first", "Pierwszy tekst", readingOrder = 0),
                TextDocumentBlock("second", "Drugi tekst", readingOrder = 1)
            ))
        ))
        var changed: EditableDocument? = null
        var exported: EditableDocument? = null
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(fixture, { changed = it }, { document, _ -> exported = document }, {})
            }
        }
        composeRule.onAllNodesWithText("↓")[0].performScrollTo().performClick()
        composeRule.onNodeWithText("Eksportuj — swobodna edycja").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("second", "first"), changed!!.pages.single().blocks.map { it.id })
            assertEquals(changed, exported)
            assertEquals(listOf("first", "second"), fixture.pages.single().blocks.map { it.id })
        }
    }
}
