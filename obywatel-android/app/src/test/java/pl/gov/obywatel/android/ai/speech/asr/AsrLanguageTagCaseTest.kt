// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.asr

import org.junit.Assert.*
import org.junit.Test

class AsrLanguageTagCaseTest {
    @Test fun acceptsExistingLanguageTagShapeRegardlessOfCase() {
        for (tag in listOf("PL-pl", "en-US", "eN-us", "DEU-de")) {
            assertEquals(tag, AsrRequest("test", tag).languageTag)
            assertEquals(setOf(tag), AsrEngineCapabilities(AsrExecutionLocation.LOCAL, setOf(tag), true, false, 1000).supportedLanguages)
        }
        assertEquals(AsrExecutionMode.LOCAL_ONLY, AsrRequest("test", "PL-pl").executionMode)
    }

    @Test fun malformedTagsRemainRejected() {
        for (tag in listOf("P", "12-pl", "pl_01", "pl-", " pol-PL", "ąb-PL")) {
            assertTrue(runCatching { AsrRequest("test", tag) }.isFailure)
            assertTrue(runCatching { AsrEngineCapabilities(AsrExecutionLocation.LOCAL, setOf(tag), true, false, 1000) }.isFailure)
        }
    }
}
