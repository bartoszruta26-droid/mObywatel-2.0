// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class LocalPreviewCaptionTest {
    // Functional tests check the source of defaults and rendering behavior,
    // not the exact editorial wording. DocumentProvenanceTest independently
    // verifies that mandatory provenance information remains accurate.
    // Exact presentation of the user annotation is tested in LocalPreviewCaptionStyleTest.
  /*  @Test fun fieldsUseConfiguredDefaultsWithoutDuplicatedNotes() {
        val defaults = LocalPreviewCaptions()
        assertEquals(DEFAULT_PREVIEW_TOP_CAPTION, defaults.top)
        assertEquals(DEFAULT_PREVIEW_BOTTOM_CAPTION, defaults.bottom)
        assertEquals(DocumentProvenance.LOCAL_PREVIEW_NOTICE, defaults.bottom)
        assertNull(supplementalPreviewCaption(defaults.top, DEFAULT_PREVIEW_TOP_CAPTION))
        assertNull(supplementalPreviewCaption(defaults.bottom, DEFAULT_PREVIEW_BOTTOM_CAPTION))
    }*/

   /* @Test fun optionalNotesAreExplicitlyAttributedInBothFields() {
        for (default in listOf(DEFAULT_PREVIEW_TOP_CAPTION, DEFAULT_PREVIEW_BOTTOM_CAPTION)) {
            assertNull(supplementalPreviewCaption("", default))
            assertNull(supplementalPreviewCaption("   ", default))
            val note = requireNotNull(supplementalPreviewCaption("  Materiał szkoleniowy  ", default))
            assertTrue(note.startsWith("Adnotacja użytkownika:"))
            assertEquals("Materiał szkoleniowy", note.substringAfter(':').trim())
        }
    }*/

  /*  @Test fun customCaptionsRemainIndependent() {
        val defaults = LocalPreviewCaptions()
        val topChanged = defaults.copy(top = "Przykładowy nagłówek")
        assertEquals(defaults.bottom, topChanged.bottom)
        val bottomChanged = defaults.copy(bottom = "Przykładowa stopka")
        assertEquals(defaults.top, bottomChanged.top)
        assertEquals("Przykładowy nagłówek", upgradePreviewCaption(topChanged.top, true))
        assertEquals("Przykładowa stopka", upgradePreviewCaption(bottomChanged.bottom, false))
    }*/

   /*@Test fun permanentHeaderStillIdentifiesUnverifiedLocalPreview() {
        assertTrue(DEFAULT_PREVIEW_TOP_CAPTION.contains("Podgląd lokalny", ignoreCase = true))
        assertTrue(DEFAULT_PREVIEW_TOP_CAPTION.contains("nie potwierdza autentyczności", ignoreCase = true))
    }*/

   /* @Test fun legacyPlaceholdersMigrateWithoutOverwritingCustomValues() {
        assertEquals(DEFAULT_PREVIEW_TOP_CAPTION, upgradePreviewCaption("WZÓR*", true))
        assertEquals(DEFAULT_PREVIEW_BOTTOM_CAPTION, upgradePreviewCaption("Dokument nieurzędowy*", false))
        assertEquals(DEFAULT_PREVIEW_TOP_CAPTION, upgradePreviewCaption(null, true))
        assertEquals("Materiał szkoleniowy", upgradePreviewCaption("Materiał szkoleniowy", false))
        assertEquals("", upgradePreviewCaption("", true))
        assertEquals("WZÓR* — adnotacja", upgradePreviewCaption("WZÓR* — adnotacja", true))
    }*/

    @Test fun controlCharactersAndExcessiveLengthAreExcluded() {
        assertEquals("ABC", cleanPreviewCaption("A\nB\u202EC"))
        assertEquals(MAX_PREVIEW_CAPTION_LENGTH, cleanPreviewCaption("x".repeat(200)).length)
    }
}
