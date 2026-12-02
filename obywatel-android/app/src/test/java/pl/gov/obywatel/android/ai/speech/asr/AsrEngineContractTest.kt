// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrEngineContractTest {
    @Test fun recognitionRequiresSpeechTextAndPreservesDictationSpacing() {
        for (silence in listOf("", " ", "\t\n", "\u00a0")) {
            assertThrows(IllegalArgumentException::class.java) {
                AsrEvent.PartialResult("test-id", silence, 0, 100, null)
            }
            assertThrows(IllegalArgumentException::class.java) {
                AsrEvent.FinalResult("test-id", silence, emptyList(), 0, 100, null)
            }
        }
        val dictated = "  próba  "
        assertEquals(dictated, AsrEvent.PartialResult("test-id", dictated, 0, 100, null).text)
        assertEquals(dictated, AsrEvent.FinalResult("test-id", dictated, emptyList(), 0, 100, null).text)
    }

    @Test
    fun recognitionRangesFitInsideTheLongestPermittedSession() {
        val limit = AsrRequest.MAX_DURATION_MS
        val lastWord = AsrWordSegment("test", limit - 1, limit, null)
        assertEquals(limit, AsrEvent.FinalResult("test-id", "test", listOf(lastWord), 0, limit, null).endTimeMs)
        for (invalid in listOf(limit + 1, Long.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { AsrWordSegment("test", 0, invalid, null) }
            assertThrows(IllegalArgumentException::class.java) {
                AsrEvent.PartialResult("test-id", "test", 0, invalid, null)
            }
            assertThrows(IllegalArgumentException::class.java) {
                AsrEvent.FinalResult("test-id", "test", emptyList(), 0, invalid, null)
            }
        }
    }

    @Test
    fun acceptsFullSecondAtPcmChunkLimitAndKeepsItsOwnBuffer() {
        val input = ByteArray(AsrAudioChunk.MAX_CHUNK_BYTES)
        input[input.lastIndex] = 42
        val chunk = AsrAudioChunk(input, 0)
        input.fill(0)
        assertEquals(AsrAudioChunk.MAX_CHUNK_BYTES, chunk.byteCount)
        assertEquals(42.toByte(), chunk.copySamples().last())
    }

    @Test
    fun diagnosticStringsOmitTranscriptSegmentsAndSessionId() {
        val secret = "Fikcyjna treść dyktowana"
        val id = "private-session"
        val word = AsrWordSegment(secret, 0, 100, null)
        val partial = AsrEvent.PartialResult(id, secret, 0, 100, null)
        val final = AsrEvent.FinalResult(id, secret, listOf(word), 0, 100, null)
        for (value in listOf(word, partial, final)) {
            assertTrue(secret !in value.toString())
            assertTrue(id !in value.toString())
        }
        assertEquals(secret, final.segments.single().text)
    }

    @Test
    fun requestDefaultsToPolishLocalDictation() {
        val request = AsrRequest(sessionId = "asr-1")

        assertEquals("pl-PL", request.languageTag)
        assertEquals(AsrRecognitionMode.DICTATION, request.mode)
        assertEquals(AsrExecutionMode.LOCAL_ONLY, request.executionMode)
        assertEquals(AsrRequest.DEFAULT_MAX_DURATION_MS, request.maxDurationMs)
    }

    @Test
    fun commandModeIsExplicitAndSeparateFromDictation() {
        val dictation = AsrRequest(sessionId = "dictation-1")
        val commands = AsrRequest(
            sessionId = "commands-1",
            mode = AsrRecognitionMode.COMMANDS
        )

        assertEquals(AsrRecognitionMode.DICTATION, dictation.mode)
        assertEquals(AsrRecognitionMode.COMMANDS, commands.mode)
    }

    @Test
    fun rejectsInvalidSessionLanguageAndDuration() {
        assertThrows(IllegalArgumentException::class.java) {
            AsrRequest(sessionId = "../session")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrRequest(sessionId = "asr-2", languageTag = "pl_PL")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrRequest(sessionId = "asr-3", maxDurationMs = 999)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrRequest(sessionId = "asr-4", maxDurationMs = 120_001)
        }
    }

    @Test
    fun audioChunkCopiesInputAndReturnedSamples() {
        val input = byteArrayOf(1, 2, 3, 4)
        val chunk = AsrAudioChunk(input, timestampMs = 10)
        input[0] = 9
        val firstCopy = chunk.copySamples()
        firstCopy[1] = 9
        val secondCopy = chunk.copySamples()

        assertEquals(4, chunk.byteCount)
        assertEquals(1.toByte(), secondCopy[0])
        assertEquals(2.toByte(), secondCopy[1])
        assertNotSame(firstCopy, secondCopy)
    }

    @Test
    fun rejectsEmptyOddSizedOversizedAndNegativeTimestampAudio() {
        assertThrows(IllegalArgumentException::class.java) {
            AsrAudioChunk(byteArrayOf(), timestampMs = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrAudioChunk(byteArrayOf(1, 2, 3), timestampMs = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrAudioChunk(ByteArray(AsrAudioChunk.MAX_CHUNK_BYTES + 2), timestampMs = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrAudioChunk(byteArrayOf(1, 2), timestampMs = -1)
        }
    }

    @Test
    fun validatesWordSegmentsAndRecognitionConfidence() {
        assertThrows(IllegalArgumentException::class.java) {
            AsrWordSegment("słowo", 10, 9, 0.8f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrWordSegment("słowo", 0, 10, 1.1f)
        }
        val segment = AsrWordSegment("dzień", 0, 250, 0.95f)
        assertEquals("dzień", segment.text)
    }

    @Test
    fun finalResultRequiresOrderedSegmentsWithinTheUtterance() {
        val ordered = listOf(
            AsrWordSegment("dzień", 0, 250, 0.9f),
            AsrWordSegment("dobry", 260, 500, 0.92f)
        )
        assertTrue(
            AsrEvent.FinalResult(
                "asr-5", "dzień dobry", ordered, 0, 500, 0.91f
            ) is AsrEvent.FinalResult
        )
        assertThrows(IllegalArgumentException::class.java) {
            AsrEvent.FinalResult(
                "asr-6",
                "dzień dobry",
                ordered.reversed(),
                0,
                500,
                0.91f
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrEvent.FinalResult(
                "asr-7",
                "dzień dobry",
                listOf(AsrWordSegment("poza", 600, 700, 0.9f)),
                0,
                500,
                0.91f
            )
        }
    }

    @Test
    fun partialAndFinalEventsKeepTheSessionIdentifier() {
        val partial = AsrEvent.PartialResult("asr-8", "dzień", 0, 200, 0.8f)
        val final = AsrEvent.FinalResult("asr-8", "dzień", emptyList(), 0, 200, 0.9f)

        assertEquals("asr-8", partial.sessionId)
        assertEquals("asr-8", final.sessionId)
    }

    @Test
    fun capabilitiesDeclareLocationLanguagesAndDuration() {
        val capabilities = AsrEngineCapabilities(
            executionLocation = AsrExecutionLocation.LOCAL,
            supportedLanguages = setOf("pl-PL"),
            supportsPartialResults = true,
            supportsWordTimestamps = false,
            maxDurationMs = 60_000
        )

        assertEquals(AsrExecutionLocation.LOCAL, capabilities.executionLocation)
        assertTrue(capabilities.supportedLanguages.contains("pl-PL"))
    }
}
