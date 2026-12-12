// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Test

/** Presentation-only conventions. Mandatory provenance and attribution are
 * checked separately; changing typography must not remove those guarantees.
 */
class LocalPreviewCaptionStyleTest {
    @Test fun optionalAnnotationUsesConsistentPunctuationAndSpacing() {
        for (default in listOf(DEFAULT_PREVIEW_TOP_CAPTION, DEFAULT_PREVIEW_BOTTOM_CAPTION)) {
            assertEquals("Adnotacja użytkownika: Materiał szkoleniowy",
                supplementalPreviewCaption("  Materiał szkoleniowy  ", default))
        }
    }

    @Test fun defaultHeaderAndFooterHaveNoOuterWhitespace() {
        for (caption in listOf(DEFAULT_PREVIEW_TOP_CAPTION, DEFAULT_PREVIEW_BOTTOM_CAPTION)) {
            assertEquals(caption.trim(), caption)
        }
    }
}
