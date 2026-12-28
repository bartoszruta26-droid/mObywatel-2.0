// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BackendRaceTest {
    @Test fun fastestCompletePairWins() {
        val race = BackendRace()
        race.record("CPU", 40)
        race.record("DSP", 1)
        race.record("GPU", 25)
        assertNull(race.winner())
        race.record("GPU", 35)
        race.record("CPU", 30)
        assertEquals("GPU", race.winner())
    }

    @Test fun tiesPreferFirstCandidate() {
        val race = BackendRace()
        listOf("CPU", "GPU", "GPU", "CPU").forEach { race.record(it, 1000000) }
        assertEquals("CPU", race.winner())
        assertTrue(race.summary().contains("CPU 1 ms"))
    }

    @Test fun providerMustAppearInExecutionEvent() {
        assertFalse(BackendRace.qnnEvent("""{"provider":"CPUExecutionProvider","name":"QNNExecutionProvider"}"""))
        assertTrue(BackendRace.qnnEvent("""{"provider" : "QNNExecutionProvider"}"""))
    }
}
