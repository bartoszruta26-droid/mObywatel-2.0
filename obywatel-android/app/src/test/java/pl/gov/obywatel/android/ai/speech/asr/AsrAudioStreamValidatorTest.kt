// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class AsrAudioStreamValidatorTest {
    private fun chunk(startMs: Long, durationMs: Int) = AsrAudioChunk(
        pcmS16le = ByteArray(durationMs * AsrAudioChunk.SAMPLE_RATE_HZ / 1_000 * AsrAudioChunk.BYTES_PER_SAMPLE),
        timestampMs = startMs
    )

    @Test
    fun acceptsContiguousChunksAndReportsSessionProgress() {
        val validator = AsrAudioStreamValidator(maxDurationMs = 2_000)

        val first = validator.accept(chunk(startMs = 0, durationMs = 1_000))
        val second = validator.accept(chunk(startMs = 1_000, durationMs = 1_000))

        assertEquals(1, first.acceptedChunkCount)
        assertEquals(16_000L, first.acceptedSampleCount)
        assertEquals(1_000L, first.endTimestampMs)
        assertEquals(2, second.acceptedChunkCount)
        assertEquals(32_000L, second.acceptedSampleCount)
        assertEquals(2_000L, second.endTimestampMs)
    }

    @Test
    fun allowsCaptureGapsButRejectsOverlappingChunks() {
        val validator = AsrAudioStreamValidator(maxDurationMs = 1_000)
        validator.accept(chunk(startMs = 0, durationMs = 100))

        val afterGap = validator.accept(chunk(startMs = 150, durationMs = 100))
        assertEquals(250L, afterGap.endTimestampMs)
        assertEquals(2, afterGap.acceptedChunkCount)

        val beforeRejectedChunk = validator.snapshot()
        assertThrows(IllegalArgumentException::class.java) {
            validator.accept(chunk(startMs = 249, durationMs = 100))
        }
        assertEquals(beforeRejectedChunk, validator.snapshot())
    }

    @Test
    fun rejectsChunksDeliveredOutOfCaptureOrder() {
        val validator = AsrAudioStreamValidator(maxDurationMs = 2_000)
        validator.accept(chunk(startMs = 500, durationMs = 100))

        assertThrows(IllegalArgumentException::class.java) {
            validator.accept(chunk(startMs = 0, durationMs = 100))
        }
        assertEquals(1, validator.snapshot().acceptedChunkCount)
    }

    @Test
    fun rejectsAChunkThatWouldExtendBeyondTheSessionLimit() {
        val validator = AsrAudioStreamValidator(maxDurationMs = 1_000)

        assertThrows(IllegalArgumentException::class.java) {
            validator.accept(chunk(startMs = 800, durationMs = 250))
        }
        assertEquals(0, validator.snapshot().acceptedChunkCount)
        assertEquals(0L, validator.snapshot().acceptedSampleCount)
        assertNull(validator.snapshot().endTimestampMs)
    }

    @Test
    fun rejectsChunkStartingAfterTheSessionLimit() {
        val validator = AsrAudioStreamValidator(maxDurationMs = 1_000)

        assertThrows(IllegalArgumentException::class.java) {
            validator.accept(chunk(startMs = 1_001, durationMs = 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            validator.accept(chunk(startMs = Long.MAX_VALUE, durationMs = 1))
        }
        assertEquals(0, validator.snapshot().acceptedChunkCount)
    }

    @Test
    fun roundsFractionalMillisecondChunkDurationUpForOverlapChecks() {
        val validator = AsrAudioStreamValidator(maxDurationMs = 1_000)
        validator.accept(AsrAudioChunk(byteArrayOf(1, 2), timestampMs = 0))

        assertThrows(IllegalArgumentException::class.java) {
            validator.accept(AsrAudioChunk(byteArrayOf(3, 4), timestampMs = 0))
        }
        val nextMillisecond = validator.accept(
            AsrAudioChunk(byteArrayOf(3, 4), timestampMs = 1)
        )
        assertEquals(2, nextMillisecond.acceptedChunkCount)
        assertEquals(2L, nextMillisecond.acceptedSampleCount)
        assertEquals(2L, nextMillisecond.endTimestampMs)
    }

    @Test
    fun validatesSessionDurationAtConstruction() {
        assertThrows(IllegalArgumentException::class.java) {
            AsrAudioStreamValidator(maxDurationMs = AsrRequest.MIN_DURATION_MS - 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AsrAudioStreamValidator(maxDurationMs = AsrRequest.MAX_DURATION_MS + 1)
        }
    }
}
