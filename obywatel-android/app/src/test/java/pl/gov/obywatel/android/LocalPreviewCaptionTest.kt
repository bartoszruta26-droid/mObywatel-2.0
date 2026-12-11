// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class LocalPreviewCaptionTest {
    @Test fun fieldsHaveExplicitNonOfficialDefaultsWithoutDuplicatedNotes() {
        val defaults = LocalPreviewCaptions()
        assertEquals("WZÓR*", defaults.top)
        assertEquals("Dokument nieurzędowy*", defaults.bottom)
        assertNull(supplementalPreviewCaption(defaults.top, DEFAULT_PREVIEW_TOP_CAPTION))
        assertNull(supplementalPreviewCaption(defaults.bottom, DEFAULT_PREVIEW_BOTTOM_CAPTION))
    }

    @Test fun optionalNotesAreExplicitlyAttributedAndCannotSupplyTheProvenanceNotice() {
        assertNull(supplementalPreviewCaption("", DEFAULT_PREVIEW_TOP_CAPTION))
        assertEquals("Adnotacja użytkownika: Materiał szkoleniowy",
            supplementalPreviewCaption("Materiał szkoleniowy", DEFAULT_PREVIEW_TOP_CAPTION))
        assertTrue(DocumentProvenance.LOCAL_PREVIEW_NOTICE.contains("nieurzędowy"))
    }

    @Test fun controlCharactersAndExcessiveLengthAreExcluded() {
        assertEquals("ABC", cleanPreviewCaption("A\nB\u202EC"))
        assertEquals(MAX_PREVIEW_CAPTION_LENGTH, cleanPreviewCaption("x".repeat(200)).length)
    }
}
