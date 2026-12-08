// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Test

class SharedDocumentPreviewLayoutTest {
    @Test fun orientationMatchesSharedDocumentGeometry() {
        assertEquals(1.586f, sharedDocumentPreviewAspectRatio("POZIOMA"), 0f)
        assertEquals(0.68f, sharedDocumentPreviewAspectRatio("PIONOWA"), 0f)
        assertEquals(0.68f, sharedDocumentPreviewAspectRatio(""), 0f)
    }
    @Test fun textScaleRemainsFiniteAndReadable() {
        assertEquals(1f, sharedDocumentPreviewTextScale(Float.NaN), 0f)
        assertEquals(1f, sharedDocumentPreviewTextScale(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0.75f, sharedDocumentPreviewTextScale(0f), 0f)
        assertEquals(1.25f, sharedDocumentPreviewTextScale(1.25f), 0f)
        assertEquals(1.5f, sharedDocumentPreviewTextScale(4f), 0f)
    }
}
