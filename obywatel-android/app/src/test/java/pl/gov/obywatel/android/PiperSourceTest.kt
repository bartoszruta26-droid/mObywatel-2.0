// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class PiperSourceTest {
    @Test fun noRecursiveOrEmptyEngine() {
        assertFalse(PiperSource("self", "v").usable("self"))
        assertFalse(PiperSource("", "v").usable("self"))
        assertFalse(PiperSource("tts", "").usable("self"))
        assertTrue(PiperSource("tts", "pl").usable("self"))
    }

    @Test fun windowsCoverEverythingIncludingLastFrame() {
        for (size in listOf(240, 72000, 144000, 144001, 264001, 480001, 1440000)) {
            val windows = piperWindows(FloatArray(size))
            var next = 0
            for (window in windows) {
                assertEquals(next, window.first)
                assertTrue(window.last - window.first + 1 in 1..144000)
                next = window.last + 1
            }
            assertEquals(size, next)
        }
    }

    @Test fun paddingDoesNotAddSpeechTokens() {
        assertEquals(25, piperTokenCount(24000, 72000, 75))
        assertEquals(150, piperTokenCount(144000, 144000, 150))
        assertEquals(1, piperTokenCount(240, 72000, 75))
    }

    @Test fun shortPiperAudioDoesNotRelaxProfileRequirements() {
        val file = File.createTempFile("piper-test-", ".wav")
        try {
            writeVoiceWave(FloatArray(24000) { if (it % 2 == 0) 0.1f else -0.1f }, file)
            assertEquals(24000, ReaderWave.reference(file, piper = true).size)
            assertTrue(runCatching { ReaderWave.reference(file) }.isFailure)
        } finally { file.delete() }
    }
}
