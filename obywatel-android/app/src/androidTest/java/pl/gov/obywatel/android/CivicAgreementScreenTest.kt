// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

class CivicAgreementScreenTest {
    @get:Rule val compose = createComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val documentId = CivicInterventionAgreementRenderer.DOCUMENT_ID
    private val values = (0..26).associate { "f$it" to "Pole_${it}_Zażółć" }
    private lateinit var recordsFile: File
    private var originalRecords: ByteArray? = null

    @Before
    fun seedSyntheticForm() {
        recordsFile = File(context.noBackupFilesDir, "official-documents.enc")
        originalRecords = recordsFile.takeIf { it.exists() }?.readBytes()
        OfficialDocumentStore.save(context, mapOf(documentId to values))
        BundledOfficialContent.invalidate()
    }

    @After
    fun restoreRecords() {
        originalRecords?.let { recordsFile.writeBytes(it) } ?: recordsFile.delete()
        BundledOfficialContent.invalidate()
    }

    private fun open(readOnly: Boolean) {
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalDocumentOcrStageRendered provides true) {
                    OfficialDocumentsScreen(onBack = {}, readOnly = readOnly, initialDocumentId = documentId)
                }
            }
        }
    }

    private fun previewText(): String = compose.onNodeWithTag("official-template-preview")
        .fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("\n") { it.text }

    private fun assertCompletePreview() {
        val text = previewText()
        val note = OfficialDocumentContentRepository.note(context, documentId, "")
        assertTrue("The document notice is part of the preview", note.isNotBlank() && text.contains(note))
        (1..7).forEach { assertTrue("Missing section $it", text.contains("§ $it.")) }
        values.values.forEach { assertTrue("Missing value $it", text.contains(it)) }
        assertTrue(text.contains("Podpis strony A"))
        assertTrue(text.contains("Podpis strony B"))
        assertFalse(text.contains("{{f"))
    }

    @Test
    fun readOnlyPreviewContainsTheWholeAgreement() {
        open(readOnly = true)
        assertCompletePreview()
    }

    @Test
    fun editorPreviewFollowsUnsavedChangesWithoutInterpretingThem() {
        open(readOnly = false)
        assertCompletePreview()
        val changed = "Zmienione dane {{f1}} | **dosłownie**"
        compose.onNode(hasSetTextAction() and hasText(values.getValue("f2")))
            .performScrollTo().performTextReplacement(changed)
        compose.onNodeWithTag("official-template-preview").assertTextContains(changed, substring = true)
        val text = previewText()
        assertFalse(text.contains(values.getValue("f2")))
        assertTrue(text.contains(values.getValue("f1")))
        assertTrue(text.contains("§ 7."))
        // Merely editing and previewing never saves the new data to the encrypted record.
        assertEquals(values.getValue("f2"), OfficialDocumentStore.loadStrict(context)[documentId]?.get("f2"))
    }
}
