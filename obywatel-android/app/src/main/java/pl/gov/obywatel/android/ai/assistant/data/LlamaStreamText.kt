// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction

/** Keeps only an incomplete UTF-8 character and the possible prefix of a stop sequence. */
internal class LlamaStreamText(private val stops: List<String>) {
    private val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    private var bytes = ByteArray(0)
    private var pending = ""
    private var total = 0
    var stopped: Boolean = false
        private set

    fun append(piece: ByteArray): String {
        check(!stopped)
        require(piece.size <= MAX_TOKEN_BYTES) { "Przekroczono limit fragmentu odpowiedzi." }
        val input = ByteBuffer.wrap(bytes + piece)
        val output = CharBuffer.allocate(input.remaining() + 2)
        decoder.decode(input, output, false).throwIfError()
        bytes = ByteArray(input.remaining()).also { input.get(it) }
        check(bytes.size <= 3) { "Nieprawidłowy fragment UTF-8." }
        output.flip()
        return accept(output.toString(), final = false)
    }

    fun finish(): String {
        if (stopped) return ""
        val input = ByteBuffer.wrap(bytes)
        val output = CharBuffer.allocate(bytes.size + 2)
        decoder.decode(input, output, true).throwIfError()
        decoder.flush(output).throwIfError()
        bytes = ByteArray(0)
        output.flip()
        return accept(output.toString(), final = true)
    }

    private fun accept(text: String, final: Boolean): String {
        if (text.length > MAX_OUTPUT_UTF16 - total) throw LlamaOutputLimitException()
        total += text.length
        pending += text
        val stopAt = stops.map { pending.indexOf(it) }.filter { it >= 0 }.minOrNull()
        if (stopAt != null) {
            stopped = true
            return pending.substring(0, stopAt).also { pending = "" }
        }
        var keep = if (final) 0 else stops.maxOfOrNull { stop ->
            (minOf(stop.length - 1, pending.length) downTo 1)
                .firstOrNull { pending.endsWith(stop.substring(0, it)) } ?: 0
        } ?: 0
        var end = pending.length - keep
        // A stop prefix or chunk boundary must not split a surrogate pair in a delta.
        if (end > 0 && end < pending.length && pending[end - 1].isHighSurrogate()) {
            end--
            keep++
        }
        val ready = pending.substring(0, end)
        pending = if (keep == 0) "" else pending.substring(end)
        return ready
    }

    private fun java.nio.charset.CoderResult.throwIfError() {
        if (isError) throwException()
        check(!isOverflow) { "Przekroczono bufor dekodowania." }
    }

    companion object {
        const val MAX_OUTPUT_UTF16 = 65_536
        const val MAX_TOKEN_BYTES = 16_384
    }
}

internal class LlamaOutputLimitException : RuntimeException()
