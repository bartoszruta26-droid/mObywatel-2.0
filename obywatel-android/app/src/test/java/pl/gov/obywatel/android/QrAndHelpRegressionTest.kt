// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QrAndHelpRegressionTest {
    @Test fun helpHasUniqueTopicsAndActualInstructions() {
        assertEquals(12, appHelpTopics.size)
        assertEquals(appHelpTopics.size, appHelpTopics.map { it.title }.toSet().size)
        assertTrue(appHelpTopics.map { it.title }.containsAll(listOf("Edycja danych i OCR", "Asystent AI i modele lokalne", "Bezpieczeństwo i dostęp")))
        assertTrue(appHelpTopics.all { it.paragraphs.size >= 2 && it.paragraphs.all { p -> p.isNotBlank() } })
        assertTrue(appHelpTopics.any { it.paragraphs.any { p -> p.contains("Archiwum materiałów") && p.contains("Ustawienia") } })
    }
}
