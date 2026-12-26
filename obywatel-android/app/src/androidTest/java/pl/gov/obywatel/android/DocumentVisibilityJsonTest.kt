// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class DocumentVisibilityJsonTest {
    @Test fun onlyVisibleIdsAreStoredAndEmptySelectionSurvives() {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val file = File.createTempFile("visibility", ".json", dir)
        try {
            val ids = setOf("identity", "receipts", "extra")
            val choices = mapOf("identity" to "dashboard", "receipts" to "other", "extra" to "hidden")
            writeVisibleDocuments(file, ids, choices)
            assertFalse(file.readText().contains("extra"))
            assertEquals(choices, readVisibleDocuments(file, ids))
            assertTrue(runCatching { writeVisibleDocuments(file, ids, mapOf("identity" to "bad")) }.isFailure)
            assertEquals(choices, readVisibleDocuments(file, ids))
            writeVisibleDocuments(file, ids, emptyMap())
            assertEquals(ids.associateWith { "hidden" }, readVisibleDocuments(file, ids))
        } finally {
            android.util.AtomicFile(file).delete()
        }
    }
}
