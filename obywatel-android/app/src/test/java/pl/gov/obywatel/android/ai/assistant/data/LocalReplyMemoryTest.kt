// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.*
import org.junit.Test

class LocalReplyMemoryTest {
    @Test fun managedUsageIsTotalMinusFree() {
        assertEquals(LocalReplyMemory(60, 25), LocalReplyMemory.fromSamples(100, 40, 25))
        assertEquals(LocalReplyMemory(0, 0), LocalReplyMemory.fromSamples(100, 100, 0))
        assertEquals(LocalReplyMemory(Long.MAX_VALUE, null),
            LocalReplyMemory.fromSamples(Long.MAX_VALUE, 0, null))
    }

    @Test fun invalidManagedSamplesAreUnavailable() {
        assertNull(LocalReplyMemory.fromSamples(-1, 0, 0))
        assertNull(LocalReplyMemory.fromSamples(100, -1, 0))
        assertNull(LocalReplyMemory.fromSamples(100, 101, 0))
    }

    @Test fun missingNativeSampleIsNotAZeroMeasurement() {
        assertEquals(LocalReplyMemory(60, null), LocalReplyMemory.fromSamples(100, 40, null))
        assertEquals(LocalReplyMemory(60, null), LocalReplyMemory.fromSamples(100, 40, -1))
        assertEquals(LocalReplyMemory(60, 0), LocalReplyMemory.fromSamples(100, 40, 0))
    }
}
