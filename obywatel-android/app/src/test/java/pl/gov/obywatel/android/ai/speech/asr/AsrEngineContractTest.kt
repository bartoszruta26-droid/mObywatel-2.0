// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.asr

import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrEngineContractTest {
    private fun engineEmitting(events: Flow<AsrEvent>): AsrEngine = object : AsrEngine {
        override val engineId = "fixture"
        override val capabilities = AsrEngineCapabilities(AsrExecutionLocation.LOCAL, setOf("pl-PL"), true, false, 60_000)
        override fun transcribe(request: AsrRequest, audio: Flow<AsrAudioChunk>) = events
        override suspend fun cancel(sessionId: String) = Unit
        override suspend fun release() = Unit
    }

    @Test fun terminalEventsStopCollectionAndNeverExposeTrailingSpeech() = runBlocking {
        val request = AsrRequest("terminal")
        for (terminal in listOf(
            AsrEvent.Completed(request.sessionId, AsrCompletionReason.END_OF_INPUT),
            AsrEvent.Failed(request.sessionId, AsrFailure(AsrFailureCode.MODEL_UNAVAILABLE, false))
        )) {
            var released = false
            val provider = engineEmitting(flow {
                try {
                    emit(terminal)
                    error("A terminal event must stop the provider collection")
                } finally {
                    released = true
                }
            })
            assertEquals(listOf(terminal), AsrExecutionPolicyEngine(provider).transcribe(request, flowOf()).toList())
            assertTrue(released)
        }
    }

    @Test fun missingTerminalProducesOneFailureForTheCurrentSession() = runBlocking {
        val request = AsrRequest("unfinished")
        val partial = AsrEvent.PartialResult(request.sessionId, "Próba", 0, 5, null)
        for (prefix in listOf(emptyList(), listOf(partial))) {
            val provider = engineEmitting(flow { prefix.forEach { emit(it) } })
            val failure = AsrEvent.Failed(request.sessionId, AsrFailure(AsrFailureCode.RUNTIME_FAILURE, false))
            assertEquals(prefix + failure, AsrExecutionPolicyEngine(provider).transcribe(request, flowOf()).toList())
        }
    }


    @Test fun dictationValidatesSyntheticAudioBeforeTheLocalProviderReceivesIt() = runBlocking {
        val accepted = mutableListOf<Long>()
        val provider = object : AsrEngine {
            override val engineId = "fixture"
            override val capabilities = AsrEngineCapabilities(AsrExecutionLocation.LOCAL, setOf("pl-PL"), true, false, 60_000)
            override fun transcribe(request: AsrRequest, audio: Flow<AsrAudioChunk>): Flow<AsrEvent> = flow {
                audio.collect { accepted += it.timestampMs }
                emit(AsrEvent.Completed(request.sessionId, AsrCompletionReason.END_OF_INPUT))
            }
            override suspend fun cancel(sessionId: String) = Unit
            override suspend fun release() = Unit
        }
        val guarded = AsrExecutionPolicyEngine(provider)
        val request = AsrRequest("synthetic", maxDurationMs = 1_000)
        val first = AsrAudioChunk(ByteArray(32), 0)
        val outside = AsrAudioChunk(ByteArray(32), 1_000)
        val error = guarded.transcribe(request, flowOf(first, outside)).single() as AsrEvent.Failed
        assertEquals(AsrFailureCode.INVALID_AUDIO, error.failure.code)
        assertEquals(listOf(0L), accepted)
        assertTrue(guarded.transcribe(request, flowOf(first)).single() is AsrEvent.Completed)
        assertEquals(listOf(0L, 0L), accepted)
    }

    @Test fun dictationRejectsForeignSessionTextBeforeDeliveringIt() = runBlocking {
        val provider = object : AsrEngine {
            override val engineId = "fixture"
            override val capabilities = AsrEngineCapabilities(AsrExecutionLocation.LOCAL, setOf("pl-PL"), true, false, 60_000)
            override fun transcribe(request: AsrRequest, audio: Flow<AsrAudioChunk>): Flow<AsrEvent> =
                flowOf(AsrEvent.PartialResult("other", "Fikcyjna treść", 0, 100, null),
                    AsrEvent.Completed(request.sessionId, AsrCompletionReason.END_OF_INPUT))
            override suspend fun cancel(sessionId: String) = Unit
            override suspend fun release() = Unit
        }
        val request = AsrRequest("current")
        val result = AsrExecutionPolicyEngine(provider).transcribe(request, flowOf()).single()
        assertEquals(AsrEvent.Failed("current", AsrFailure(AsrFailureCode.RUNTIME_FAILURE, false)), result)
    }

    @Test fun resultTimesRespectTheRequestedSessionLimit() = runBlocking {
        val request = AsrRequest("short", maxDurationMs = 1_000)
        val valid = AsrEvent.PartialResult(request.sessionId, "próba", 0, 1_000, null)
        val lateResults = listOf(
            valid.copy(endTimeMs = 1_001),
            AsrEvent.FinalResult(request.sessionId, "próba", emptyList(), 999, 1_001, null)
        )
        for (late in lateResults) {
            val provider = object : AsrEngine {
                override val engineId = "fixture"
                override val capabilities = AsrEngineCapabilities(AsrExecutionLocation.LOCAL, setOf("pl-PL"), true, false, 60_000)
                override fun transcribe(request: AsrRequest, audio: Flow<AsrAudioChunk>) =
                    flowOf(valid, late, AsrEvent.Completed(request.sessionId, AsrCompletionReason.END_OF_INPUT))
                override suspend fun cancel(sessionId: String) = Unit
                override suspend fun release() = Unit
            }
            assertEquals(
                listOf(valid, AsrEvent.Failed(request.sessionId, AsrFailure(AsrFailureCode.RUNTIME_FAILURE, false))),
                AsrExecutionPolicyEngine(provider).transcribe(request, flowOf()).toList()
            )
        }
    }

    @Test fun remoteRecognitionRequiresExplicitModeBeforeAccessToAudio() = runBlocking {
        var invocations = 0
        var recordings = 0
        val provider = object : AsrEngine {
            override val engineId = "fixture"
            override val capabilities = AsrEngineCapabilities(
                AsrExecutionLocation.REMOTE, setOf("pl-PL"), false, false, 60_000
            )
            override fun transcribe(request: AsrRequest, audio: Flow<AsrAudioChunk>): Flow<AsrEvent> {
                invocations++
                return flow {
                    audio.single()
                    emit(AsrEvent.Completed(request.sessionId, AsrCompletionReason.END_OF_INPUT))
                }
            }
            override suspend fun cancel(sessionId: String) = Unit
            override suspend fun release() = Unit
        }
        val guarded = AsrExecutionPolicyEngine(provider)
        val audio = flow {
            recordings++
            emit(AsrAudioChunk(byteArrayOf(0, 0), 0))
        }
        val request = AsrRequest("session-test")
        val blocked = guarded.transcribe(request, audio).single() as AsrEvent.Failed
        assertEquals(AsrFailureCode.NETWORK_DISALLOWED, blocked.failure.code)
        assertEquals(0, invocations)
        assertEquals(0, recordings)
        val approved = request.copy(executionMode = AsrExecutionMode.REMOTE_USER_APPROVED)
        assertTrue(guarded.transcribe(approved, audio).single() is AsrEvent.Completed)
        assertEquals(1, invocations)
        assertEquals(1, recordings)
    }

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

    @Test fun negotiatesLanguageDurationAndInterimTextBeforeUsingAudio() = runBlocking {
        var invocations = 0
        var recordings = 0
        val audio = flow {
            recordings++
            emit(AsrAudioChunk(byteArrayOf(0, 0), 0))
        }
        val provider = object : AsrEngine {
            override val engineId = "fixture"
            override val capabilities = AsrEngineCapabilities(AsrExecutionLocation.LOCAL, setOf("pl-PL"), false, false, 1_000)
            override fun transcribe(request: AsrRequest, audio: Flow<AsrAudioChunk>) = flow {
                invocations++
                assertEquals(1_000L, request.maxDurationMs)
                assertEquals(false, request.emitPartialResults)
                audio.single()
                emit(AsrEvent.PartialResult(request.sessionId, "robocze", 0, 10, null))
                emit(AsrEvent.FinalResult(request.sessionId, "gotowe", emptyList(), 0, 100, null))
                emit(AsrEvent.Completed(request.sessionId, AsrCompletionReason.END_OF_INPUT))
            }
            override suspend fun cancel(sessionId: String) = Unit
            override suspend fun release() = Unit
        }
        val engine = AsrExecutionPolicyEngine(provider)
        val unsupported = AsrRequest("fixture", languageTag = "de-DE")
        val failure = engine.transcribe(unsupported, audio).single() as AsrEvent.Failed
        assertEquals(AsrFailureCode.UNSUPPORTED_LANGUAGE, failure.failure.code)
        assertEquals(0, invocations)
        assertEquals(0, recordings)

        val accepted = unsupported.copy(languageTag = "pl-pl")
        val events = engine.transcribe(accepted, audio).toList()
        assertEquals(listOf(
            AsrEvent.FinalResult("fixture", "gotowe", emptyList(), 0, 100, null),
            AsrEvent.Completed("fixture", AsrCompletionReason.END_OF_INPUT)
        ), events)
        assertEquals(1, invocations)
        assertEquals(1, recordings)
    }
}
