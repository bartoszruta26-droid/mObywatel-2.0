// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TtsEngineContractTest {
    private fun voice(
        id: String = "pl-pl-gosia-medium",
        version: String = "1.0.0",
        languageTag: String = "pl-PL",
        runtimeId: String = "sherpa-onnx",
        artifactFormat: String = "onnx",
        sampleRateHz: Int = 22_050,
        licenseId: String = "MIT"
    ) = TtsVoiceDescriptor(id, version, languageTag, runtimeId, artifactFormat, sampleRateHz, licenseId)

    @Test
    fun acceptsPolishVoiceDescriptorWithoutBindingToOneRuntimeOrFormat() {
        assertEquals("pl-PL", voice().languageTag)
        assertEquals("other-runtime", voice(runtimeId = "other-runtime").runtimeId)
        assertEquals("gguf-tts", voice(artifactFormat = "gguf-tts").artifactFormat)
    }

    @Test
    fun rejectsUnsafeIdentifiersInvalidLanguageAndInvalidSampleRate() {
        assertThrows(IllegalArgumentException::class.java) { voice(id = "../voice") }
        assertThrows(IllegalArgumentException::class.java) { voice(languageTag = "pl_PL") }
        assertThrows(IllegalArgumentException::class.java) { voice(sampleRateHz = 7_999) }
        assertThrows(IllegalArgumentException::class.java) { voice(licenseId = " ") }
    }

    @Test
    fun validatesFiniteBoundedSynthesisOptions() {
        assertEquals(1.0f, TtsOptions().speed)
        TtsOptions(speed = 0.5f, pitch = 2.0f, volume = 0.0f, speakerId = 0)

        assertThrows(IllegalArgumentException::class.java) { TtsOptions(speed = Float.NaN) }
        assertThrows(IllegalArgumentException::class.java) { TtsOptions(speed = 2.1f) }
        assertThrows(IllegalArgumentException::class.java) { TtsOptions(pitch = Float.POSITIVE_INFINITY) }
        assertThrows(IllegalArgumentException::class.java) { TtsOptions(volume = -0.1f) }
        assertThrows(IllegalArgumentException::class.java) { TtsOptions(speakerId = -1) }
    }

    @Test
    fun acceptsProsodyControlsAndMapsPlannedClauseToRuntimeOptions() {
        val source = "Uwaga: należy sprawdzić dawkę."
        val segment = TtsPolishTextNormalizer.normalize(source).prosodyPlan.segments.last()
        val options = segment.toTtsOptions(volume = 0.8f, speakerId = 2)

        assertEquals(TtsSpeechRate.SLOW.multiplier, options.speed)
        assertEquals(TtsProsodyStyle.ENUNCIATED, options.prosodyStyle)
        assertEquals(TtsPitchRange.WIDE, options.pitchRange)
        assertEquals(0.8f, options.volume)
        assertEquals(2, options.speakerId)
    }

    @Test
    fun calculatesPcmFramesAndRejectsIncompleteInterleavedFrames() {
        val mono = TtsPcmChunk(
            sequence = 0,
            sampleRateHz = 22_050,
            channelCount = 1,
            pcmS16Le = ByteArray(20)
        )
        assertEquals(10, mono.frameCount)

        val stereo = TtsPcmChunk(
            sequence = 1,
            sampleRateHz = 22_050,
            channelCount = 2,
            pcmS16Le = ByteArray(40)
        )
        assertEquals(10, stereo.frameCount)

        assertThrows(IllegalArgumentException::class.java) {
            TtsPcmChunk(0, 22_050, 1, ByteArray(3))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TtsPcmChunk(0, 22_050, 2, ByteArray(6))
        }
        assertThrows(IllegalArgumentException::class.java) {
            TtsPcmChunk(-1, 22_050, 1, ByteArray(2))
        }
    }

    @Test
    fun loadResultRestrictsAudioChannelLayout() {
        TtsLoadResult("voice", 22_050, 1, setOf(TtsCapability.STREAMING))
        assertThrows(IllegalArgumentException::class.java) {
            TtsLoadResult("voice", 22_050, 3, emptySet())
        }
    }
}
