// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ui.documents

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.gov.obywatel.android.documentprocessing.EditableDocument
import pl.gov.obywatel.android.documentprocessing.EditablePage
import pl.gov.obywatel.android.documentprocessing.TextDocumentBlock
import pl.gov.obywatel.android.ui.theme.ObywatelTheme

class EditableDocumentWorkingCopyPreviewTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun previewShowsEditedTextAndDoesNotMutateSource() {
        val source = EditableDocument("preview-fixture", "Kopia robocza", listOf(
            EditablePage(1, 595f, 842f, listOf(TextDocumentBlock("first", "Pierwotna treść")))
        ))
        var changed: EditableDocument? = null
        composeRule.setContent {
            ObywatelTheme {
                EditableDocumentEditorPanel(source, { changed = it }, { _, _ -> }, {})
            }
        }
        composeRule.onNodeWithTag("working-copy-preview").assertDoesNotExist()
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("Poprawiona treść")
        composeRule.onNodeWithText("Podgląd").performScrollTo().performClick()
        composeRule.onNode(hasText("Poprawiona treść") and hasAnyAncestor(hasTestTag("working-copy-preview")))
            .performScrollTo().assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals("Pierwotna treść", (source.pages.single().blocks.single() as TextDocumentBlock).text)
            assertEquals("Poprawiona treść", (changed!!.pages.single().blocks.single() as TextDocumentBlock).text)
        }
    }
}
