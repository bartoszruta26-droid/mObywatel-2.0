// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreviewTiltStateInstrumentedTest {
    @Test fun initialValueIsNeutral() {
        assertEquals(PreviewTilt(), PreviewTiltState().value)
    }

    @Test fun singleUpdatePublishesBothAxes() {
        val state = PreviewTiltState()
        val sample = PreviewTilt(3f, -7f)
        Snapshot.withMutableSnapshot { state.update(sample) }
        assertEquals(sample, state.value)
    }

    @Test fun resetClearsBothAxes() {
        val state = PreviewTiltState()
        Snapshot.withMutableSnapshot { state.update(PreviewTilt(10f, -15f)) }
        Snapshot.withMutableSnapshot { state.reset() }
        assertEquals(PreviewTilt(), state.value)
    }

    @Test fun priorSnapshotRetainsCoherentPairDuringLaterUpdate() {
        val state = PreviewTiltState()
        val previous = PreviewTilt(4f, -8f)
        val next = PreviewTilt(-12f, 9f)
        Snapshot.withMutableSnapshot { state.update(previous) }
        val snapshot = Snapshot.takeSnapshot()
        try {
            Snapshot.withMutableSnapshot { state.update(next) }
            assertEquals(previous, snapshot.enter { state.value })
            assertEquals(next, state.value)
        } finally {
            snapshot.dispose()
        }
    }

    @Test fun independentPreviewStatesDoNotShareTilt() {
        val first = PreviewTiltState()
        val second = PreviewTiltState()
        Snapshot.withMutableSnapshot { first.update(PreviewTilt(6f, -10f)) }
        assertEquals(PreviewTilt(), second.value)
    }
}
