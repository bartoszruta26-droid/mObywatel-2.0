// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.*
import org.junit.Test

class LocalInferenceResourcesTest {
    @Test fun defaultsAreConservativeOnSingleAndMultiCoreDevices() {
        assertEquals(1, LocalInferenceResources.threads(LocalInferenceResources.DEFAULT_THREADS, 1))
        assertEquals(2, LocalInferenceResources.threads(LocalInferenceResources.DEFAULT_THREADS, 8))
    }

    @Test fun boundsPreferenceByDeviceAndPolicy() {
        assertEquals(3, LocalInferenceResources.threads(8, 3))
        assertEquals(4, LocalInferenceResources.threads(8, 16))
        assertEquals(1, LocalInferenceResources.threads(0, 8))
    }

    @Test fun abnormalProcessorCountsAndPreferencesRemainBounded() {
        for (processors in listOf(Int.MIN_VALUE, 0, 1, 2, 4, 8, Int.MAX_VALUE)) {
            for (preferred in listOf(Int.MIN_VALUE, 0, 1, 2, 4, 8, Int.MAX_VALUE)) {
                val result = LocalInferenceResources.threads(preferred, processors)
                assertTrue(result in 1..LocalInferenceResources.MAX_THREADS)
                assertTrue(result <= LocalInferenceResources.maximum(processors))
            }
        }
    }

    @Test fun profilesUseStableNamesAndSafeDefaults() {
        assertEquals(16, LocalReplyProfile.entries.size)
        assertEquals(40960, LocalReplyProfile.MAXIMUM.contextTokens)
        assertEquals(5120, LocalReplyProfile.MAXIMUM.outputTokens)
        for (profile in LocalReplyProfile.entries) {
            assertEquals(profile, LocalReplyProfile.fromStored(profile.name))
            assertTrue(profile.contextTokens in 1024..40960)
            assertTrue(profile.outputTokens in 64..5120)
            assertTrue(profile.outputTokens < profile.contextTokens)
        }
        for (unknown in listOf(null, "", "0", "unknown", "extended")) {
            assertEquals(LocalReplyProfile.STANDARD, LocalReplyProfile.fromStored(unknown))
        }
        assertEquals(2048, LocalReplyProfile.STANDARD.contextTokens)
        assertEquals(128, LocalReplyProfile.STANDARD.outputTokens)
    }
    @Test fun batterySavingCapsOnlyTheEffectiveRequestBudget() {
        for (processors in listOf(0, 1, 2, 4, 16, Int.MAX_VALUE)) {
            for (preferred in listOf(-1, 1, 2, 3, 4, Int.MAX_VALUE)) {
                val normal = LocalInferenceResources.threads(preferred, processors)
                assertEquals(normal, LocalInferenceResources.effectiveThreads(preferred, processors, false))
                assertEquals(minOf(normal, 2), LocalInferenceResources.effectiveThreads(preferred, processors, true))
            }
        }
        assertEquals(4, LocalInferenceResources.effectiveThreads(4, 8, false))
        assertEquals(2, LocalInferenceResources.effectiveThreads(4, 8, true))
    }
}
