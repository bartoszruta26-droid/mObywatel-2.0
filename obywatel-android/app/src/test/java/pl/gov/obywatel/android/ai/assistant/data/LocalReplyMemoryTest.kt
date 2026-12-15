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
    @Test fun differencesPreserveDirectionAndMissingNativeSamples() {
        val before = LocalReplyMemory(60, 25)
        assertEquals(20L, LocalReplyMemory(80, 10).managedDeltaFrom(before))
        assertEquals(-60L, LocalReplyMemory(0, 0).managedDeltaFrom(before))
        assertEquals(-15L, LocalReplyMemory(80, 10).nativeDeltaFrom(before))
        assertEquals(0L, before.nativeDeltaFrom(before))
        assertNull(LocalReplyMemory(80, null).nativeDeltaFrom(before))
        assertNull(before.nativeDeltaFrom(LocalReplyMemory(80, null)))
    }

    @Test fun differencesDoNotOverflowForNonnegativeLongSamples() {
        val empty = LocalReplyMemory(0, 0)
        val full = LocalReplyMemory(Long.MAX_VALUE, Long.MAX_VALUE)
        assertEquals(Long.MAX_VALUE, full.managedDeltaFrom(empty))
        assertEquals(-Long.MAX_VALUE, empty.managedDeltaFrom(full))
        assertEquals(Long.MAX_VALUE, full.nativeDeltaFrom(empty))
        assertEquals(-Long.MAX_VALUE, empty.nativeDeltaFrom(full))
    }
}
