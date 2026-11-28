// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityHistoryStoreTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun diagnosticEntryContainsSafeMetadataButNotExceptionMessage() {
        ActivityHistoryStore.clear(context)
        try {
            ActivityDiagnostics.record(
                context = context,
                module = "pdf.ocr",
                operation = "Rozpoznanie dokumentu",
                outcome = "Błąd",
                durationMs = 1250L,
                error = IllegalStateException("SENSITIVE_DOCUMENT_CONTENT")
            )

            val entry = ActivityHistoryStore.load(context).single()
            assertEquals("Diagnostyka", entry.category)
            assertEquals("Rozpoznanie dokumentu", entry.action)
            assertTrue(entry.details.contains("pdf.ocr"))
            assertTrue(entry.details.contains("1250 ms"))
            assertTrue(entry.details.contains("IllegalStateException"))
            assertFalse(entry.details.contains("SENSITIVE_DOCUMENT_CONTENT"))
            assertTrue(entry.details.contains("Błąd"))
        } finally {
            ActivityHistoryStore.clear(context)
        }
    }

    @Test
    fun historyKeepsOnlyTheNewestThreeHundredEntries() {
        ActivityHistoryStore.clear(context)
        try {
            repeat(305) { index ->
                ActivityHistoryStore.record(context, "Dokumenty", "Zdarzenie $index")
            }

            val entries = ActivityHistoryStore.load(context)
            assertEquals(300, entries.size)
            assertEquals("Zdarzenie 304", entries.first().action)
            assertEquals("Zdarzenie 5", entries.last().action)
        } finally {
            ActivityHistoryStore.clear(context)
        }
    }
}
