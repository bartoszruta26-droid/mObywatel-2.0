// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class LocalPreviewCaptionTest {
    @Test fun fieldsHaveExplicitNonOfficialDefaultsWithoutDuplicatedNotes() {
        val defaults = LocalPreviewCaptions()
        assertEquals("WZÓR • Podgląd lokalny — nie potwierdza autentyczności", defaults.top)
        assertEquals("Dokument nieurzędowy — nie potwierdza tożsamości ani uprawnień.", defaults.bottom)
        assertNull(supplementalPreviewCaption(defaults.top, DEFAULT_PREVIEW_TOP_CAPTION))
        assertNull(supplementalPreviewCaption(defaults.bottom, DEFAULT_PREVIEW_BOTTOM_CAPTION))
    }

    @Test fun optionalNotesAreExplicitlyAttributedAndCannotSupplyTheProvenanceNotice() {
        assertNull(supplementalPreviewCaption("", DEFAULT_PREVIEW_TOP_CAPTION))
        assertEquals("Adnotacja użytkownika: Materiał szkoleniowy",
            supplementalPreviewCaption("Materiał szkoleniowy", DEFAULT_PREVIEW_TOP_CAPTION))
        assertTrue(DocumentProvenance.LOCAL_PREVIEW_NOTICE.contains("nieurzędowy"))
    }

    @Test fun legacyPlaceholdersMigrateWithoutOverwritingCustomValues() {
        assertEquals(DEFAULT_PREVIEW_TOP_CAPTION, upgradePreviewCaption("WZÓR*", true))
        assertEquals(DEFAULT_PREVIEW_BOTTOM_CAPTION, upgradePreviewCaption("Dokument nieurzędowy*", false))
        assertEquals(DEFAULT_PREVIEW_TOP_CAPTION, upgradePreviewCaption(null, true))
        assertEquals("Materiał szkoleniowy", upgradePreviewCaption("Materiał szkoleniowy", false))
        assertEquals("", upgradePreviewCaption("", true))
        assertEquals("WZÓR* — adnotacja", upgradePreviewCaption("WZÓR* — adnotacja", true))
    }

    @Test fun controlCharactersAndExcessiveLengthAreExcluded() {
        assertEquals("ABC", cleanPreviewCaption("A\nB\u202EC"))
        assertEquals(MAX_PREVIEW_CAPTION_LENGTH, cleanPreviewCaption("x".repeat(200)).length)
    }
    @Test fun singleFooterRetainsProvenanceAndOptionalUserText() {
        assertEquals(DocumentProvenance.LOCAL_PREVIEW_NOTICE, previewBottomCaption(DEFAULT_PREVIEW_BOTTOM_CAPTION))
        assertEquals(DocumentProvenance.LOCAL_PREVIEW_NOTICE, previewBottomCaption(""))
        assertEquals(DocumentProvenance.LOCAL_PREVIEW_NOTICE + " Adnotacja użytkownika: Materiał szkoleniowy",
            previewBottomCaption("Materiał szkoleniowy"))
    }
}
