// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.speech.asr

/**
 * Bounded, single-session validation of timestamped PCM chunks before they reach an ASR runtime.
 *
 * Timestamps are relative to the beginning of the session. Gaps are allowed (for example after
 * a capture interruption), but chunks must not overlap or arrive out of order. The validator
 * deliberately does not capture audio, resample it, persist it, or decide whether a session
 * should continue after a platform lifecycle event.
 *
 * Create one instance per [AsrRequest]. Calls are synchronized so an adapter may safely validate
 * chunks delivered by more than one producer thread; the adapter must still preserve the order
 * in which audio was captured.
 */
class AsrAudioStreamValidator(
    private val maxDurationMs: Long
) {
    private var acceptedChunkCount = 0
    private var acceptedSampleCount = 0L
    private var previousEndTimestampMs: Long? = null

    init {
        require(maxDurationMs in AsrRequest.MIN_DURATION_MS..AsrRequest.MAX_DURATION_MS) {
            "Limit strumienia audio musi mieścić się w zakresie dozwolonym dla sesji ASR."
        }
    }

    /**
     * Validates and records one chunk. A rejected chunk does not change validator state.
     *
     * Chunk duration is rounded up to the next millisecond because the domain timestamp has
     * millisecond precision while PCM may contain a fractional millisecond at its boundary.
     */
    @Synchronized
    fun accept(chunk: AsrAudioChunk): AsrAudioStreamSnapshot {
        require(chunk.timestampMs <= maxDurationMs) {
            "Znacznik czasu porcji audio przekracza limit sesji ASR."
        }

        val sampleCount = chunk.byteCount.toLong() / AsrAudioChunk.BYTES_PER_SAMPLE
        val durationMs = (sampleCount + SAMPLES_PER_MILLISECOND - 1L) / SAMPLES_PER_MILLISECOND
        val endTimestampMs = Math.addExact(chunk.timestampMs, durationMs)

        require(endTimestampMs <= maxDurationMs) {
            "Porcja audio przekracza limit czasu sesji ASR."
        }

        val previousEnd = previousEndTimestampMs
        require(previousEnd == null || chunk.timestampMs >= previousEnd) {
            "Porcje audio nachodzą na siebie lub zostały przekazane poza kolejnością."
        }

        val nextSampleCount = Math.addExact(acceptedSampleCount, sampleCount)
        val maxSampleCount = Math.multiplyExact(maxDurationMs, SAMPLES_PER_MILLISECOND)
        require(nextSampleCount <= maxSampleCount) {
            "Łączna liczba próbek przekracza limit sesji ASR."
        }

        val nextChunkCount = Math.addExact(acceptedChunkCount, 1)

        // Commit state only after every validation has succeeded.
        acceptedSampleCount = nextSampleCount
        acceptedChunkCount = nextChunkCount
        previousEndTimestampMs = endTimestampMs

        return snapshot()
    }

    @Synchronized
    fun snapshot(): AsrAudioStreamSnapshot = AsrAudioStreamSnapshot(
        acceptedChunkCount = acceptedChunkCount,
        acceptedSampleCount = acceptedSampleCount,
        endTimestampMs = previousEndTimestampMs
    )

    companion object {
        private const val SAMPLES_PER_MILLISECOND = AsrAudioChunk.SAMPLE_RATE_HZ / 1_000L
    }
}

data class AsrAudioStreamSnapshot(
    val acceptedChunkCount: Int,
    val acceptedSampleCount: Long,
    val endTimestampMs: Long?
)
